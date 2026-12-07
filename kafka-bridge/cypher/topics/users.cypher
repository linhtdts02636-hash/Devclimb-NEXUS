WITH __value AS row
CALL (row) {
  WITH row WHERE toString(row.__deleted) = 'true'
  MATCH (user:User {id: row.user_id})
  DETACH DELETE user
}
CALL (row) {
  WITH row WHERE toString(row.__deleted) <> 'true'
  MERGE (:User {id: row.user_id})
}
