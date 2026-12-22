#ifndef KATARIBE_MEMORY_SQLITE_H
#define KATARIBE_MEMORY_SQLITE_H
#include <stddef.h>
#if defined(__GNUC__)
#define KM_EXPORT __attribute__((visibility("default")))
#else
#define KM_EXPORT
#endif
#ifdef __cplusplus
extern "C" {
#endif
KM_EXPORT void *km_open(const char *path);
KM_EXPORT char *km_query(void *handle, const char *sql, const char *arguments_json);
KM_EXPORT const char *km_error(void *handle);
KM_EXPORT void km_release(char *value);
KM_EXPORT void km_close(void *handle);
#ifdef __cplusplus
}
#endif
#endif
