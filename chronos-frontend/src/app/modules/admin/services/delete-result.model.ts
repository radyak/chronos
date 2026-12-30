/** Outcome of a delete that the user has to confirm. A failed delete is an error, not a result. */
export type DeleteResult = 'deleted' | 'cancelled';
