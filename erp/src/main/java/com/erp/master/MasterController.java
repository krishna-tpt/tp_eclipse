package com.erp.master;

import com.erp.common.Activatable;
import com.erp.common.BaseEntity;
import com.erp.common.NotFoundException;
import com.erp.security.Perm;
import jakarta.validation.Valid;
import org.springframework.beans.BeanUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/** Generic CRUD for simple master data. Delete = deactivate (history is never lost). */
@Transactional
public abstract class MasterController<T extends BaseEntity & Activatable> {
    private final JpaRepository<T, Long> repo;
    private final String label;

    protected MasterController(JpaRepository<T, Long> repo, String label) {
        this.repo = repo;
        this.label = label;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public Page<T> list(Pageable pageable) {
        return repo.findAll(pageable);
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public T get(@PathVariable Long id) {
        return repo.findById(id).orElseThrow(() -> new NotFoundException(label, id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Perm.AdminOnly
    public T create(@Valid @RequestBody T body) {
        body.setId(null);
        return repo.save(body);
    }

    @PutMapping("/{id}")
    @Perm.AdminOnly
    public T update(@PathVariable Long id, @Valid @RequestBody T body) {
        T existing = repo.findById(id).orElseThrow(() -> new NotFoundException(label, id));
        BeanUtils.copyProperties(body, existing, "id", "createdAt", "updatedAt", "createdBy", "updatedBy");
        return repo.save(existing);
    }

    @DeleteMapping("/{id}")
    @Perm.AdminOnly
    public void deactivate(@PathVariable Long id) {
        T existing = repo.findById(id).orElseThrow(() -> new NotFoundException(label, id));
        existing.setActive(false);
    }
}
