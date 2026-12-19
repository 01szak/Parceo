package pl.parceo.service.core;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import pl.parceo.model.constant.JoinOperator;
import pl.parceo.model.constant.Operation;
import jakarta.annotation.Nullable;
import jakarta.validation.constraints.NotNull;

import java.util.ArrayList;
import java.util.List;

@Getter
@Builder
@AllArgsConstructor
public class SearchCriteria {

    @Nullable private Join object;
    @Nullable private Operation operation;
    @Nullable private String value;
    @Nullable private String secondValue;
    @Nullable private JoinOperator joinOperator;
    @Nullable private List<SearchCriteria> nested;

    public record Join (@NotNull String key, @Nullable Join inner) {
        public Join(@NotNull String key) {
            this(key, null);
        }
    }

    @JsonIgnore
    public boolean isGroup() {
        return nested != null && !nested.isEmpty();
    }

    @lombok.Builder
    public static SearchCriteriaBuilder builder() {
        return new SearchCriteriaBuilder();
    }

    public static class SearchCriteriaBuilder {
        private final List<SearchCriteria> searchCriteriaList = new ArrayList<>();
        private JoinOperator pendingOperator;

        static SearchCriteria group(JoinOperator operator, List<SearchCriteria> children) {
            return new SearchCriteria(null, null, null, null, operator, children);
        }

        public SearchCriteriaBuilder and() {
            return close(JoinOperator.AND);
        }

        public SearchCriteriaBuilder or() {
            return close(JoinOperator.OR);
        }

        public SearchCriteriaBuilder and(SearchCriteriaBuilder builder) {
            return nest(builder, JoinOperator.AND);
        }

        public SearchCriteriaBuilder or(SearchCriteriaBuilder builder) {
            return nest(builder, JoinOperator.OR);
        }

        private SearchCriteriaBuilder close(JoinOperator operator) {
            flush();
            pendingOperator = operator;
            return this;
        }

        private SearchCriteriaBuilder nest(SearchCriteriaBuilder builder, JoinOperator operator) {
            flush();
            searchCriteriaList.add(group(operator, builder.drain()));
            pendingOperator = null;
            return this;
        }

        private void flush() {
            if (object == null) {
                return;
            }
            searchCriteriaList.add(new SearchCriteria(object, operation, value, secondValue, pendingOperator, null));
            object = null;
            operation = null;
            value = null;
            secondValue = null;
        }

        private List<SearchCriteria> drain() {
            flush();
            return searchCriteriaList;
        }

        private SearchCriteria build() {
            throw new UnsupportedOperationException("build method is not supported in SearchCriteriaBuilder, please use buildArray");
        }

        /*
         *  Use this method for criteria chaining
         */
        public SearchCriteria[] buildArray() {
            flush();
            return searchCriteriaList.toArray(SearchCriteria[]::new);
        }
    }
}
