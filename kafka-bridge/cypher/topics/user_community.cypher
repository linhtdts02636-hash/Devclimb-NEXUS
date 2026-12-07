WITH __value AS row,
     // Older databases have no ucom_ismember / ucom_isbanned columns; a missing column means "member, not banned".
     toString(__value.__deleted) <> 'true'
       AND (__value.ucom_isowner OR coalesce(__value.ucom_ismember, true))
       AND NOT coalesce(__value.ucom_isbanned, false) AS belongs
CALL (row, belongs) {
  WITH row, belongs WHERE NOT belongs
  MATCH (:User {id: row.user_id})-[membership:BELONGS_TO]->(:Community {id: row.comm_id})
  DELETE membership
}
CALL (row, belongs) {
  WITH row, belongs WHERE belongs
  MERGE (user:User {id: row.user_id})
  MERGE (community:Community {id: row.comm_id})
  MERGE (user)-[membership:BELONGS_TO]->(community)
  SET membership.isOwner = row.ucom_isowner
}
