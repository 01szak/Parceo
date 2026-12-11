package pl.parceo.service.core;

import org.apache.commons.lang3.StringUtils;
import pl.parceo.exception.ClientSideException;
import pl.parceo.model.constant.JoinOperator;
import pl.parceo.model.entity.DbObject;
import pl.parceo.repository.CRUDRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;


@Service
@Transactional
public abstract class CRUDServiceImpl<T extends DbObject> implements CRUDService<T> {

    private static final Sort UPDATED_AT_DESC = Sort.by(
            Sort.Direction.DESC,"updatedAt"
    );

     private class SpecificationBuilder {

        public Specification<T> build(SearchCriteria...criteria) {
            if (criteria == null || criteria.length == 0) {
                return Specification.where((Specification<T>) null);
            }

            return combine(Arrays.asList(criteria));
        }

        private Specification<T> combine(List<SearchCriteria> criteria) {
            var spec = Specification.where(toSpecification(criteria.getFirst()));

            for (var next : criteria.subList(1, criteria.size())) {
                if (JoinOperator.OR.equals(next.getJoinOperator())) {
                    spec = spec.or(toSpecification(next));
                } else {
                    spec = spec.and(toSpecification(next));
                }
            }
            return spec;
        }

        private Specification<T> toSpecification(SearchCriteria criteria) {
            return criteria.isGroup()
                    ? combine(criteria.getNested())
                    : new GenericSpecification<>(criteria);
        }
    }

    @Override
    public Page<T> findBy(Pageable pageable, SearchCriteria ...searchCriteria) {
         if (pageable == null || pageable.isUnpaged()) {
             pageable = Pageable.unpaged(UPDATED_AT_DESC);
         }

        if (pageable.getSort().isEmpty()) {
            pageable = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), UPDATED_AT_DESC);
        }

        if (searchCriteria != null) {
            Arrays.stream(searchCriteria).forEach(this::validate);
        }

        if (
                searchCriteria == null
                || searchCriteria.length == 0
                || Arrays.stream(searchCriteria).anyMatch(this::hasEmptyKey)
        ) {
            return findAll(pageable);
        }

        var specification = buildSpecification(searchCriteria);
        return getRepository().findAll(specification, pageable);
    }

    private Specification<T> buildSpecification(SearchCriteria[] searchCriteria) {
        return new SpecificationBuilder().build(searchCriteria);
    }

    /*
     * An empty group would otherwise be taken for a criterion with an empty key and switch the whole search off,
     * and a condition without an operation or a value fails in GenericSpecification with a NullPointerException,
     * so both are refused with a client error. A condition without a key keeps meaning "no filtering" (hasEmptyKey).
     */
    private void validate(SearchCriteria searchCriteria) {
        if (searchCriteria == null) {
            throw new ClientSideException("search criterion cannot be null");
        }
        if (searchCriteria.getNested() != null) {
            if (searchCriteria.getNested().isEmpty()) {
                throw new ClientSideException("a search group needs at least one condition");
            }
            searchCriteria.getNested().forEach(this::validate);
            return;
        }
        if (hasEmptyKey(searchCriteria)) {
            return;
        }
        if (searchCriteria.getOperation() == null) {
            throw new ClientSideException("operation is required in a search condition");
        }
        if (searchCriteria.getValue() == null) {
            throw new ClientSideException("value is required in a search condition");
        }
    }

    private boolean hasEmptyKey(SearchCriteria searchCriteria) {
        if (searchCriteria.isGroup()) {
            return searchCriteria.getNested().stream().anyMatch(this::hasEmptyKey);
        }
        return searchCriteria.getObject() == null || StringUtils.isBlank(searchCriteria.getObject().key());
    }

    public Page<T> findBy(SearchCriteria ...searchCriteria) {
        return findBy(null, searchCriteria);
    }

    @Override
    public T create(T t){
        return getRepository().save(t);
    }

    @Override
    public Page<T> findAll(Pageable pageable){
        var sort = pageable.getSort();

        if (sort.isEmpty()) {
            pageable = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), UPDATED_AT_DESC);
        }
        return getRepository().findAll(pageable);
    }

    @Override
    @EntityGraph
    public Page<T> findAll(){
        return findAll(Pageable.unpaged(UPDATED_AT_DESC));
    }

    @Override
    public T findById(int id){
        return getRepository().findById(id).orElseThrow();
    }

    @Override
    public T update(T t){
        return getRepository().save(t);
    }

    @Override
    public List<T> update(List<T> t){
        return getRepository().saveAll(t);
    }

    @Override
    public void deleteById(int id){
        getRepository().deleteById(id);
    }

    @Override
    public void delete(T t){
        getRepository().delete(t);
    }

    @Override
    public void deleteAll(List<T> t){
        getRepository().deleteAll(t);
    }

    protected abstract CRUDRepository<T> getRepository();

}
