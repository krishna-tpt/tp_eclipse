package com.erp;

import com.erp.common.DocumentNumberService;
import com.erp.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The context only starts if (1) Flyway migrated an empty PostgreSQL and (2) Hibernate ddl-auto=validate accepts that schema,
 * so merely running these tests proves migrations and entities agree. The tests below check the database-level guarantees.
 */
class DatabaseAndMigrationIT extends AbstractIntegrationTest {

    @Autowired JdbcTemplate jdbc;
    @Autowired DocumentNumberService numbers;

    @Test
    void flywayAppliedSchemaAndReferenceData() {
        List<String> versions = jdbc.queryForList("select version from flyway_schema_history where success order by installed_rank", String.class);
        assertThat(versions).contains("1", "2");        // V1 schema + V2 reference data
        Integer tables = jdbc.queryForObject("select count(*) from information_schema.tables where table_schema = 'public' and table_type = 'BASE TABLE'", Integer.class);
        assertThat(tables).isGreaterThanOrEqualTo(47);
    }

    @Test
    void seederCreatedAdminAndDefaults() {
        assertThat(jdbc.queryForObject("select count(*) from users where username = 'admin'", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from user_roles ur join users u on u.id = ur.user_id where u.username = 'admin' and ur.role = 'SUPER_ADMIN'", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from warehouses where code = 'MAIN'", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from tax_rates", Integer.class)).isGreaterThanOrEqualTo(5);
    }

    @Test
    void databaseRefusesInvalidStock() {
        String code = uid();
        jdbc.update("insert into warehouses(code, name, active) values (?, 'DB test', true)", "W-" + code);
        jdbc.update("insert into products(code, name, min_stock_level, reorder_level, active) values (?, 'DB test', 0, 0, true)", "P-" + code);
        long wh = jdbc.queryForObject("select id from warehouses where code = ?", Long.class, "W-" + code);
        long pr = jdbc.queryForObject("select id from products where code = ?", Long.class, "P-" + code);

        // reserved > physical
        assertThatThrownBy(() -> jdbc.update("insert into inventory_stock(product_id, warehouse_id, physical_qty, reserved_qty, damaged_qty) values (?,?,5,6,0)", pr, wh))
                .isInstanceOf(DataIntegrityViolationException.class);
        // negative physical
        assertThatThrownBy(() -> jdbc.update("insert into inventory_stock(product_id, warehouse_id, physical_qty, reserved_qty, damaged_qty) values (?,?,-1,0,0)", pr, wh))
                .isInstanceOf(DataIntegrityViolationException.class);
        // valid row, then duplicate (product, warehouse)
        jdbc.update("insert into inventory_stock(product_id, warehouse_id, physical_qty, reserved_qty, damaged_qty) values (?,?,5,2,0)", pr, wh);
        assertThatThrownBy(() -> jdbc.update("insert into inventory_stock(product_id, warehouse_id, physical_qty, reserved_qty, damaged_qty) values (?,?,1,0,0)", pr, wh))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void documentNumbersAreUniqueUnderParallelLoad() throws Exception {
        String prefix = "CT" + uid().substring(0, 4);
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Callable<String>> jobs = java.util.stream.IntStream.range(0, 40).<Callable<String>>mapToObj(i -> () -> numbers.next(prefix)).toList();
            Set<String> seen = new HashSet<>();
            for (Future<String> f : pool.invokeAll(jobs)) seen.add(f.get());
            assertThat(seen).hasSize(40);
            assertThat(seen).allMatch(n -> n.matches(prefix + "-\\d{4}-\\d{6}"));
            assertThat(seen).contains(prefix + "-" + java.time.Year.now().getValue() + "-000001", prefix + "-" + java.time.Year.now().getValue() + "-000040");
        } finally {
            pool.shutdown();
        }
    }
}
