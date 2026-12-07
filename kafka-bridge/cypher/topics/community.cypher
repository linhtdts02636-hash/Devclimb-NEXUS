WITH __value AS row
CALL (row) {
  WITH row WHERE toString(row.__deleted) = 'true'
  MATCH (community:Community {id: row.comm_id})
  DETACH DELETE community
}
CALL (row) {
  WITH row WHERE toString(row.__deleted) <> 'true'
  MERGE (:Community {id: row.comm_id})
}
