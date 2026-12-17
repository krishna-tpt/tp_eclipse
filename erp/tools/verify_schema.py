# Cross-checks every JPA entity against the Flyway migrations by running them on a throw-away embedded PostgreSQL.
# Run after changing an entity or adding a migration (no Docker needed):
#     pip install pgserver "psycopg[binary]"
#     python tools/verify_schema.py [--with-sample]     (--with-sample also executes db/sample/*.sql)
# Prints every missing/extra column, wrong type, varchar length or numeric precision. Exit code 1 on problems.
import re, glob, os, sys, tempfile, pathlib, warnings
warnings.filterwarnings('ignore')
import pgserver, psycopg
import pathlib as _p
ROOT = _p.Path(__file__).resolve().parent.parent
SRC = str(ROOT / 'src/main/java')
def snake(s): return re.sub(r'([a-z0-9])([A-Z])', r'\1_\2', s).lower()

def match_brace(t, i, o='{', c='}'):
    d = 0
    for j in range(i, len(t)):
        if t[j] == o: d += 1
        elif t[j] == c:
            d -= 1
            if d == 0: return j
    raise ValueError('unbalanced')

CLASS_RE = re.compile(r'((?:@[\w.]+(?:\((?:[^()]|\([^()]*\))*\))?\s*)*)(?:public\s+)?(?:abstract\s+)?(?:static\s+)?(?:final\s+)?(class|record|interface|enum)\s+(\w+)(?:\s+extends\s+([\w.]+))?(?:\s+implements\s+[^{]+)?\s*\{')

classes = {}   # key (file, name) -> info
by_name = {}
def parse_file(path):
    text = open(path).read()
    def scan(body, offset_text, owner):
        pos = 0
        out = []
        while True:
            m = CLASS_RE.search(body, pos)
            if not m: break
            kind, name, ext = m.group(2), m.group(3), m.group(4)
            start = m.end() - 1
            end = match_brace(body, start)
            inner = body[start + 1:end]
            out.append((m.group(1) or '', kind, name, ext, inner))
            pos = end + 1
        return out
    for ann, kind, name, ext, inner in scan(text, text, None):
        register(path, ann, kind, name, ext, inner)
def register(path, ann, kind, name, ext, inner):
    # nested classes
    nested = []
    pos = 0; rest = inner
    while True:
        m = CLASS_RE.search(rest, pos)
        if not m: break
        start = m.end() - 1; end = match_brace(rest, start)
        nested.append((m.group(1) or '', m.group(2), m.group(3), m.group(4), rest[start + 1:end]))
        rest = rest[:m.start()] + ' ' + rest[end + 1:]
        pos = m.start()
    info = dict(path=path, name=name, ext=ext, ann=ann, kind=kind, fields=parse_fields(rest))
    classes[(path, name)] = info
    by_name.setdefault(name, []).append(info)
    for a, k, n, e, i2 in nested: register(path, a, k, n, e, i2)

def strip_methods(body):
    out = []; depth_p = 0; i = 0
    while i < len(body):
        ch = body[i]
        if ch == '(': depth_p += 1
        elif ch == ')': depth_p -= 1
        if ch == '{' and depth_p == 0:
            j = match_brace(body, i); out.append(';'); i = j + 1; continue
        out.append(ch); i += 1
    return ''.join(out)

def parse_fields(body):
    flds = []
    for st in strip_methods(body).split(';'):
        st = ' '.join(st.split())
        if 'private ' not in st or ' static ' in st or '(' in st.split('private ')[-1].split('=')[0]: continue
        pre, _, tail = st.rpartition('private ')
        tail = tail.split('=')[0].strip()
        m = re.match(r'(.+?)\s+(\w+)$', tail)
        if not m: continue
        flds.append(dict(type=m.group(1).strip(), name=m.group(2), ann=pre))
    return flds

def ann_arg(ann, an, key):
    m = re.search(r'@' + an + r'\(((?:[^()]|\((?:[^()]|\([^()]*\))*\))*)\)', ann)
    if not m: return None
    k = re.search(key + r'\s*=\s*"([^"]*)"', m.group(1))
    if k: return k.group(1)
    return None
def ann_raw(ann, an, key):
    m = re.search(r'@' + an + r'\(((?:[^()]|\((?:[^()]|\([^()]*\))*\))*)\)', ann)
    if not m: return None
    k = re.search(key + r'\s*=\s*([\w.]+)', m.group(1))
    return k.group(1) if k else None

for p in glob.glob(SRC + '/**/*.java', recursive=True): parse_file(p)

def lookup(name, path):
    c = classes.get((path, name))
    if c: return c
    lst = by_name.get(name, [])
    return lst[0] if lst else None

def column_for(f, path):
    """returns list of (col, kind, nullable_required, length, precision, scale) for a field, or []"""
    a, t = f['ann'], f['type']
    if '@Transient' in a or '@OneToMany' in a or '@ElementCollection' in a or '@ManyToMany' in a: return []
    if '@ManyToOne' in a:
        col = ann_arg(a, 'JoinColumn', 'name') or snake(f['name']) + '_id'
        nn = ann_raw(a, 'ManyToOne', 'optional') == 'false'
        return [(col, 'fk', nn, None, None, None)]
    col = ann_arg(a, 'Column', 'name') or snake(f['name'])
    nn = ann_raw(a, 'Column', 'nullable') == 'false' or t in ('int', 'boolean', 'long')
    ln = ann_raw(a, 'Column', 'length'); pr = ann_raw(a, 'Column', 'precision'); sc = ann_raw(a, 'Column', 'scale')
    if '@Enumerated' in a: kind = 'enum'
    elif t == 'String': kind = 'string'
    elif t in ('int', 'Integer'): kind = 'int'
    elif t in ('long', 'Long'): kind = 'long'
    elif t in ('boolean', 'Boolean'): kind = 'bool'
    elif t == 'BigDecimal': kind = 'dec'
    elif t == 'LocalDate': kind = 'date'
    elif t == 'LocalDateTime': kind = 'ts'
    else: kind = 'string' if t == 'Role' else 'unknown:' + t
    return [(col, kind, nn, int(ln) if ln else None, int(pr) if pr else None, int(sc) if sc else None)]

def collect(info, path):
    cols = {}
    if info['ext']:
        parent = lookup(info['ext'], path)
        if parent and 'MappedSuperclass' in parent['ann'] or parent and parent['kind'] == 'class' and 'Entity' not in parent['ann']:
            cols.update(collect(parent, parent['path']))
    for f in info['fields']:
        for c in column_for(f, path): cols[c[0]] = c
    return cols

expected = {}   # table -> {col: spec}
for (path, name), info in classes.items():
    if '@Entity' not in info['ann']: continue
    table = ann_arg(info['ann'], 'Table', 'name')
    if not table: print('NO @Table for', name); continue
    cols = collect(info, path)
    expected.setdefault(table, {}).update(cols)
    for f in info['fields']:
        a = f['ann']
        if '@ElementCollection' in a:
            ct = ann_arg(a, 'CollectionTable', 'name')
            jc = re.search(r'joinColumns\s*=\s*@JoinColumn\(name\s*=\s*"([^"]+)"', a).group(1)
            m = re.search(r'<(\w+)>', f['type']); el = m.group(1)
            t = expected.setdefault(ct, {}); t[jc] = (jc, 'fk', True, None, None, None)
            if el == 'Role':
                col = ann_arg(a, 'Column', 'name') or 'role'
                t[col] = (col, 'enum', True, 30, None, None)
            else:
                emb = lookup(el, path)
                for ef in emb['fields']:
                    for c in column_for(ef, emb['path']): t[c[0]] = c
        if '@ManyToMany' in a:
            jt = ann_arg(a, 'JoinTable', 'name')
            jc = re.search(r'joinColumns\s*=\s*@JoinColumn\(name\s*=\s*"([^"]+)"', a).group(1)
            ic = re.search(r'inverseJoinColumns\s*=\s*@JoinColumn\(name\s*=\s*"([^"]+)"', a).group(1)
            t = expected.setdefault(jt, {}); t[jc] = (jc, 'fk', True, None, None, None); t[ic] = (ic, 'fk', True, None, None, None)

# ---------- run migration on real PostgreSQL and compare
sql = '\n'.join(f.read_text() for f in sorted((ROOT / 'src/main/resources/db/migration').glob('V*.sql'), key=lambda f: int(re.match(r'V(\d+)', f.name).group(1))))
srv = pgserver.get_server(tempfile.mkdtemp())
problems = []
with psycopg.connect(srv.get_uri(), autocommit=True) as c:
    c.execute(sql)
    if '--with-sample' in sys.argv:
        for f in sorted((ROOT / 'src/main/resources/db/sample').glob('V*.sql')): c.execute(f.read_text())
    rows = c.execute("""select table_name, column_name, data_type, character_maximum_length, numeric_precision, numeric_scale, is_nullable
                        from information_schema.columns where table_schema='public'""").fetchall()
    db = {}
    for t, col, dt, ln, pr, sc, nul in rows: db.setdefault(t, {})[col] = (dt, ln, pr, sc, nul == 'YES')
    for t in sorted(set(db) | set(expected)):
        if t not in db: problems.append(f'TABLE MISSING in SQL: {t}'); continue
        if t not in expected: problems.append(f'table only in SQL (no entity): {t}'); continue
        for col in expected[t]:
            if col not in db[t]: problems.append(f'{t}.{col}: column missing in SQL')
        for col in db[t]:
            if col not in expected[t]: problems.append(f'{t}.{col}: column in SQL but not in entity')
        for col, (cn, kind, nn, ln, pr, sc) in expected[t].items():
            if col not in db[t]: continue
            dt, dln, dpr, dsc, nullable = db[t][col]
            want = {'fk': 'bigint', 'long': 'bigint', 'int': 'integer', 'bool': 'boolean', 'date': 'date', 'ts': 'timestamp without time zone',
                    'string': 'character varying', 'enum': 'character varying', 'dec': 'numeric'}.get(kind)
            if want and dt != want: problems.append(f'{t}.{col}: type {dt} != expected {want}')
            if kind in ('string', 'enum') and dln != (ln or 255) and not (ln is None and dln is not None and kind == 'enum'):
                problems.append(f'{t}.{col}: varchar length {dln} != expected {ln or 255}')
            if kind == 'dec' and (dpr, dsc) != (pr or 19, sc if sc is not None else 2): problems.append(f'{t}.{col}: numeric({dpr},{dsc}) != ({pr},{sc})')
            if nn and nullable and col != 'id': problems.append(f'WARN {t}.{col}: entity says NOT NULL but SQL allows null')
            if kind.startswith('unknown'): problems.append(f'{t}.{col}: unmapped java type {kind}')
print('entity tables parsed:', len(expected), '| SQL tables:', len(db))
print('\n'.join(problems) if problems else 'ENTITY <-> SQL: all tables, columns, types, lengths, precision/scale match')
if problems: sys.exit(1)
