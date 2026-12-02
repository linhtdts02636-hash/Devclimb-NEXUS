WITH __value AS row
CALL (row) {
  WITH row WHERE toString(row.__deleted) = 'true'
  MATCH (:User {id: row.user_id})-[reaction:REACTS_TO]->(:Post {id: row.post_id})
  DELETE reaction
}
CALL (row) {
  WITH row WHERE toString(row.__deleted) <> 'true'
  MERGE (user:User {id: row.user_id})
  MERGE (post:Post {id: row.post_id})
  MERGE (user)-[reaction:REACTS_TO]->(post)
  SET reaction.isLiked = (row.reac_type = 'LIKE')
}
