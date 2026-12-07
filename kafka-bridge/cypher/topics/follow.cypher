WITH __value AS row
CALL (row) {
  WITH row WHERE toString(row.__deleted) = 'true'
  MATCH (:User {id: row.foll_followerid})-[follows:FOLLOWS]->(:User {id: row.foll_followeeid})
  DELETE follows
}
CALL (row) {
  WITH row WHERE toString(row.__deleted) <> 'true'
  MERGE (follower:User {id: row.foll_followerid})
  MERGE (followee:User {id: row.foll_followeeid})
  MERGE (follower)-[:FOLLOWS]->(followee)
}
