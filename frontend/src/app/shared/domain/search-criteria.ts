import {Join, SearchCriteria} from '../../api';

/**
 * A criteria that compares a property. The generated type has object / operation / value optional
 * because a group carries none of them, so this keeps them required for comparisons.
 */
export type LeafCriteria = SearchCriteria & Required<Pick<SearchCriteria, 'object' | 'operation' | 'value'>>;

type CriteriaExtras = Omit<Partial<SearchCriteria>, 'object' | 'operation' | 'value'>;

/**
 * Turns a property path into the nested join the backend expects:
 * 'checkin' -> {key: 'checkin'}, 'camperPlace.camperPlaceType.id' -> camperPlace -> camperPlaceType -> id.
 */
export function joinPath(path: string): Join {
  const [key, ...rest] = path.split('.');
  return rest.length ? {key, inner: joinPath(rest.join('.'))} : {key};
}

/** A criteria on a (possibly nested) property path, joined with AND unless stated otherwise. */
export function criteria(
  path: string,
  operation: NonNullable<SearchCriteria['operation']>,
  value: string,
  extra: CriteriaExtras = {}
): LeafCriteria {
  return {object: joinPath(path), operation, value, joinOperator: 'AND', ...extra};
}

/**
 * One bracket: the nested criteria are combined among themselves and the result is joined to the
 * criteria before the group with joinOperator, so (a OR b) AND c needs no particular ordering.
 */
export function group(nested: SearchCriteria[], joinOperator: SearchCriteria['joinOperator'] = 'AND'): SearchCriteria {
  return {joinOperator, nested};
}
