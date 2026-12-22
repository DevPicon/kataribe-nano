#include "memory_sqlite.h"
#include "sqlite3.h"
#include "sqlite-vec.h"
#include <stdlib.h>
#include <string.h>

/* Every connection uses our namespaced SQLite core and static vec registration. */
void *km_open(const char *path) {
    sqlite3 *db = NULL;
    if (sqlite3_open_v2(path, &db, SQLITE_OPEN_READWRITE | SQLITE_OPEN_CREATE | SQLITE_OPEN_FULLMUTEX, NULL) != SQLITE_OK) {
        if (db) sqlite3_close_v2(db);
        return NULL;
    }
    if (sqlite3_vec_init(db, NULL, NULL) != SQLITE_OK) {
        sqlite3_close_v2(db);
        return NULL;
    }
    sqlite3_busy_timeout(db, 5000);
    return db;
}

/* Bound arguments are nullable strings. SQLite handles numeric affinity and vec JSON. */
static int bind_arguments(sqlite3 *db, sqlite3_stmt *statement, const char *json) {
    sqlite3_stmt *args = NULL;
    if (sqlite3_prepare_v2(db, "SELECT value,type FROM json_each(?) ORDER BY key", -1, &args, NULL) != SQLITE_OK)
        return SQLITE_ERROR;
    sqlite3_bind_text(args, 1, json, -1, SQLITE_TRANSIENT);
    int index = 1, result;
    while ((result = sqlite3_step(args)) == SQLITE_ROW) {
        int code;
        if (sqlite3_column_type(args, 0) == SQLITE_NULL)
            code = sqlite3_bind_null(statement, index++);
        else
            code = sqlite3_bind_text(statement, index++, (const char *)sqlite3_column_text(args, 0), sqlite3_column_bytes(args, 0), SQLITE_TRANSIENT);
        if (code != SQLITE_OK) { sqlite3_finalize(args); return code; }
    }
    sqlite3_finalize(args);
    if (result != SQLITE_DONE || index - 1 != sqlite3_bind_parameter_count(statement)) return SQLITE_ERROR;
    return SQLITE_OK;
}

/* Callers select one JSON-encoded column. JSON cannot contain literal newlines. */
char *km_query(void *handle, const char *sql, const char *arguments_json) {
    sqlite3 *db = handle;
    sqlite3_stmt *statement = NULL;
    if (!db || sqlite3_prepare_v2(db, sql, -1, &statement, NULL) != SQLITE_OK) return NULL;
    if (bind_arguments(db, statement, arguments_json) != SQLITE_OK) { sqlite3_finalize(statement); return NULL; }
    size_t length = 0, capacity = 64;
    char *output = malloc(capacity);
    if (!output) { sqlite3_finalize(statement); return NULL; }
    output[0] = 0;
    int result;
    while ((result = sqlite3_step(statement)) == SQLITE_ROW) {
        const char *value = (const char *)sqlite3_column_text(statement, 0);
        if (!value) value = "null";
        size_t count = strlen(value);
        if (length + count + 2 > capacity) {
            capacity = (length + count + 2) * 2;
            char *next = realloc(output, capacity);
            if (!next) { free(output); sqlite3_finalize(statement); return NULL; }
            output = next;
        }
        memcpy(output + length, value, count);
        length += count;
        output[length++] = '\n';
        output[length] = 0;
    }
    sqlite3_finalize(statement);
    if (result != SQLITE_DONE) { free(output); return NULL; }
    return output;
}
const char *km_error(void *handle) { return sqlite3_errmsg(handle); }
void km_release(char *value) { free(value); }
void km_close(void *handle) { if (handle) sqlite3_close_v2(handle); }

#ifdef KM_JNI
#include <jni.h>
#include <stdint.h>
static char *utf8(JNIEnv *env, jbyteArray input) {
    jsize size = (*env)->GetArrayLength(env, input);
    char *bytes = malloc((size_t)size + 1);
    if (!bytes) return NULL;
    (*env)->GetByteArrayRegion(env, input, 0, size, (jbyte *)bytes);
    bytes[size] = 0;
    return bytes;
}
JNIEXPORT jlong JNICALL Java_dev_picon_mobile_ondevice_kataribenano_memory_nativebridge_NativeMemorySql_open(
    JNIEnv *env, jobject self, jbyteArray path) {
    (void)self;
    char *p = utf8(env, path);
    if (!p) return 0;
    void *db = km_open(p);
    free(p);
    return (jlong)(intptr_t)db;
}
JNIEXPORT jbyteArray JNICALL Java_dev_picon_mobile_ondevice_kataribenano_memory_nativebridge_NativeMemorySql_query(
    JNIEnv *env, jobject self, jlong handle, jbyteArray sql, jbyteArray args) {
    (void)self;
    char *s = utf8(env, sql);
    char *a = utf8(env, args);
    if (!s || !a) { free(s); free(a); return NULL; }
    char *result = km_query((void *)(intptr_t)handle, s, a);
    free(s); free(a);
    if (!result) {
        jclass exception = (*env)->FindClass(env, "java/lang/IllegalStateException");
        (*env)->ThrowNew(env, exception, km_error((void *)(intptr_t)handle));
        return NULL;
    }
    jsize size = (jsize)strlen(result);
    jbyteArray output = (*env)->NewByteArray(env, size);
    if (output) (*env)->SetByteArrayRegion(env, output, 0, size, (const jbyte *)result);
    km_release(result);
    return output;
}
JNIEXPORT void JNICALL Java_dev_picon_mobile_ondevice_kataribenano_memory_nativebridge_NativeMemorySql_close(
    JNIEnv *env, jobject self, jlong handle) {
    (void)env; (void)self;
    km_close((void *)(intptr_t)handle);
}
#endif
