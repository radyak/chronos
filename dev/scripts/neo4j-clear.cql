// Deletes all nodes and relationships of the local dev Neo4j (container `data-db` in docker-compose.yaml).
// Constraints and indexes are kept.
//
//   docker exec -i data-db cypher-shell -u neo4j -p password < dev/scripts/neo4j-clear.cql
//
// In the Neo4j Browser (http://localhost:7474), prefix the statement with `:auto`, because
// CALL { … } IN TRANSACTIONS needs an auto-commit transaction.
//
// Batched, so that it also works on databases too large to delete in one transaction.
// DETACH DELETE removes each node together with its relationships.

MATCH (n)
CALL (n) {
  DETACH DELETE n
} IN TRANSACTIONS OF 10000 ROWS;
