#include <assert.h>
#include <stdio.h>
#include "sqlite3.h"
#include "sqlite-vec.h"

static void exec_ok(sqlite3 *db, const char *sql) {
  char *message = NULL;
  int result = sqlite3_exec(db, sql, NULL, NULL, &message);
  if (result != SQLITE_OK) fprintf(stderr, "%s\n", message);
  sqlite3_free(message);
  assert(result == SQLITE_OK);
}

int main(void) {
  sqlite3 *db = NULL;
  assert(sqlite3_auto_extension((void (*)(void))sqlite3_vec_init) == SQLITE_OK);
  assert(sqlite3_open(":memory:", &db) == SQLITE_OK);
  exec_ok(db, "CREATE VIRTUAL TABLE f USING fts5(text);");
  exec_ok(db, "CREATE VIRTUAL TABLE v USING vec0(embedding float[2] distance_metric=cosine);");
  exec_ok(db, "BEGIN; INSERT INTO f(rowid,text) VALUES(1,'Seraphine heals poison'); INSERT INTO v(rowid,embedding) VALUES(1,'[1,0]'); COMMIT;");
  sqlite3_stmt *statement = NULL;
  assert(sqlite3_prepare_v2(db, "SELECT rowid,distance FROM v WHERE embedding MATCH '[1,0]' AND k=1", -1, &statement, NULL) == SQLITE_OK);
  assert(sqlite3_step(statement) == SQLITE_ROW);
  assert(sqlite3_column_int(statement,0) == 1);
  assert(sqlite3_column_double(statement,1) == 0.0);
  sqlite3_finalize(statement);
  assert(sqlite3_prepare_v2(db,"SELECT count(*) FROM f WHERE f MATCH 'poison'",-1,&statement,NULL)==SQLITE_OK);
  assert(sqlite3_step(statement)==SQLITE_ROW && sqlite3_column_int(statement,0)==1);
  sqlite3_finalize(statement);
  printf("{\"sqlite\":\"%s\",\"fts5\":true,\"vec0\":true,\"static_registration\":true}\n",sqlite3_libversion());
  sqlite3_close(db);
  return 0;
}
