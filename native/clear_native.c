#include <jni.h>
#include <jvmti.h>
#include <stdlib.h>
#include <string.h>
#include <windows.h>

/* Self-written JVMTI/JNI support for NativeRefs. */

static JavaVM *g_vm = NULL;
static jvmtiEnv *g_jvmti = NULL;

static jint init_jvmti(JavaVM *vm) {
    if (g_jvmti != NULL) {
        return 0;
    }
    if (vm == NULL) {
        return -1;
    }
    jvmtiEnv *jvmti = NULL;
    jint rc = (*vm)->GetEnv(vm, (void **)&jvmti, JVMTI_VERSION_1_2);
    if (rc != JNI_OK || jvmti == NULL) {
        return rc == 0 ? -1 : rc;
    }
    jvmtiCapabilities caps;
    memset(&caps, 0, sizeof(caps));
    caps.can_tag_objects = 1;
    (*jvmti)->AddCapabilities(jvmti, &caps);
    g_vm = vm;
    g_jvmti = jvmti;
    return 0;
}

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm, void *reserved) {
    g_vm = vm;
    init_jvmti(vm);
    return JNI_VERSION_1_8;
}

static jvmtiEnv *jvmti(JNIEnv *env) {
    if (g_jvmti != NULL) {
        return g_jvmti;
    }
    JavaVM *vm = g_vm;
    if (vm == NULL) {
        (*env)->GetJavaVM(env, &vm);
    }
    if (init_jvmti(vm) != 0) {
        return NULL;
    }
    return g_jvmti;
}

JNIEXPORT jint JNICALL Java_wakaba_hiiro_fuckrainmelody_util_NativeRefs_envRc
        (JNIEnv *env, jclass cls) {
    return jvmti(env) != NULL ? 0 : -1;
}

JNIEXPORT jobjectArray JNICALL Java_wakaba_hiiro_fuckrainmelody_util_NativeRefs_loadedClasses0
        (JNIEnv *env, jclass cls) {
    jvmtiEnv *j = jvmti(env);
    if (j == NULL) {
        return NULL;
    }
    jint count = 0;
    jclass *classes = NULL;
    if ((*j)->GetLoadedClasses(j, &count, &classes) != JVMTI_ERROR_NONE) {
        return NULL;
    }
    jclass classClass = (*env)->FindClass(env, "java/lang/Class");
    if (classClass == NULL) {
        (*j)->Deallocate(j, (unsigned char *)classes);
        return NULL;
    }
    if ((*env)->PushLocalFrame(env, count + 16) < 0) {
        (*j)->Deallocate(j, (unsigned char *)classes);
        return NULL;
    }
    jobjectArray result = (*env)->NewObjectArray(env, count, classClass, NULL);
    for (jint i = 0; i < count && result != NULL; i++) {
        (*env)->SetObjectArrayElement(env, result, i, classes[i]);
    }
    (*j)->Deallocate(j, (unsigned char *)classes);
    return (*env)->PopLocalFrame(env, result);
}

typedef struct {
    jlong next;
    DWORD deadline;
} TagContext;

static jvmtiIterationControl JNICALL tag_object(jlong class_tag, jlong size,
                                                jlong *tag_ptr, void *user_data) {
    TagContext *ctx = (TagContext *)user_data;
    if (GetTickCount64() > ctx->deadline) {
        return JVMTI_ITERATION_ABORT;
    }
    if (*tag_ptr == 0) {
        *tag_ptr = ctx->next++;
    }
    return JVMTI_ITERATION_CONTINUE;
}

static jlong g_tag_base = 1;

typedef struct {
    jlong first_target;
    jlong last_target;
    jlong *tags;
    jint count;
    jint capacity;
    DWORD deadline;
} RefContext;

static void add_tag(RefContext *ctx, jlong tag) {
    if (tag == 0) {
        return;
    }
    for (jint i = 0; i < ctx->count; i++) {
        if (ctx->tags[i] == tag) {
            return;
        }
    }
    if (ctx->count == ctx->capacity) {
        jint next = ctx->capacity == 0 ? 64 : ctx->capacity * 2;
        jlong *grown = (jlong *)realloc(ctx->tags, (size_t)next * sizeof(jlong));
        if (grown == NULL) {
            return;
        }
        ctx->tags = grown;
        ctx->capacity = next;
    }
    ctx->tags[ctx->count++] = tag;
}

static jint JNICALL reference_seen(jvmtiHeapReferenceKind kind,
                                   const jvmtiHeapReferenceInfo *info,
                                   jlong class_tag, jlong referrer_class_tag,
                                   jlong size, jlong *tag_ptr,
                                   jlong *referrer_tag_ptr, jint length,
                                   void *user_data) {
    RefContext *ctx = (RefContext *)user_data;
    if (GetTickCount64() > ctx->deadline) {
        return JVMTI_VISIT_ABORT;
    }
    if (tag_ptr != NULL && *tag_ptr >= ctx->first_target && *tag_ptr <= ctx->last_target) {
        if (referrer_tag_ptr != NULL) {
            add_tag(ctx, *referrer_tag_ptr);
        }
    }
    return JVMTI_VISIT_OBJECTS;
}

JNIEXPORT jobjectArray JNICALL Java_wakaba_hiiro_fuckrainmelody_util_NativeRefs_loadedStaticClasses0
        (JNIEnv *env, jclass cls) {
    jvmtiEnv *j = jvmti(env);
    if (j == NULL) {
        return NULL;
    }
    jint count = 0;
    jclass *classes = NULL;
    if ((*j)->GetLoadedClasses(j, &count, &classes) != JVMTI_ERROR_NONE) {
        return NULL;
    }
    jclass classClass = (*env)->FindClass(env, "java/lang/Class");
    if (classClass == NULL) {
        (*j)->Deallocate(j, (unsigned char *)classes);
        return NULL;
    }
    if ((*env)->PushLocalFrame(env, count + 16) < 0) {
        (*j)->Deallocate(j, (unsigned char *)classes);
        return NULL;
    }
    jobjectArray result = (*env)->NewObjectArray(env, count, classClass, NULL);
    jint kept = 0;
    for (jint i = 0; i < count && result != NULL; i++) {
        jclass klass = classes[i];
        jint field_count = 0;
        jfieldID *fields = NULL;
        if (klass == NULL || (*j)->GetClassFields(j, klass, &field_count, &fields) != JVMTI_ERROR_NONE) {
            continue;
        }
        jboolean has_static_ref = JNI_FALSE;
        for (jint f = 0; f < field_count; f++) {
            jint mods = 0;
            char *sig = NULL;
            if ((*j)->GetFieldModifiers(j, klass, fields[f], &mods) != JVMTI_ERROR_NONE) {
                continue;
            }
            if ((mods & 0x0008) == 0) {
                continue;
            }
            char *name = NULL;
            char *generic = NULL;
            if ((*j)->GetFieldName(j, klass, fields[f], &name, &sig, &generic) == JVMTI_ERROR_NONE
                    && sig != NULL && (sig[0] == 'L' || sig[0] == '[')) {
                has_static_ref = JNI_TRUE;
            }
            if (name != NULL) {
                (*j)->Deallocate(j, (unsigned char *)name);
            }
            if (sig != NULL) {
                (*j)->Deallocate(j, (unsigned char *)sig);
            }
            if (generic != NULL) {
                (*j)->Deallocate(j, (unsigned char *)generic);
            }
            if (has_static_ref) {
                break;
            }
        }
        (*j)->Deallocate(j, (unsigned char *)fields);
        if (has_static_ref) {
            (*env)->SetObjectArrayElement(env, result, kept++, klass);
        }
    }
    jobjectArray trimmed = NULL;
    if (result != NULL) {
        trimmed = (*env)->NewObjectArray(env, kept, classClass, NULL);
        for (jint i = 0; i < kept; i++) {
            jobject value = (*env)->GetObjectArrayElement(env, result, i);
            (*env)->SetObjectArrayElement(env, trimmed, i, value);
            (*env)->DeleteLocalRef(env, value);
        }
    }
    (*j)->Deallocate(j, (unsigned char *)classes);
    return (*env)->PopLocalFrame(env, trimmed);
}

typedef struct {
    jlong first_target;
    jlong last_target;
    jlong next_tag;
    jlong *tags;
    jint count;
    jint capacity;
    DWORD deadline;
} FastContext;

static void fast_add_tag(FastContext *ctx, jlong tag) {
    if (tag == 0) {
        return;
    }
    for (jint i = 0; i < ctx->count; i++) {
        if (ctx->tags[i] == tag) {
            return;
        }
    }
    if (ctx->count == ctx->capacity) {
        jint next = ctx->capacity == 0 ? 64 : ctx->capacity * 2;
        jlong *grown = (jlong *)realloc(ctx->tags, (size_t)next * sizeof(jlong));
        if (grown == NULL) {
            return;
        }
        ctx->tags = grown;
        ctx->capacity = next;
    }
    if (ctx->count < ctx->capacity) {
        ctx->tags[ctx->count++] = tag;
    }
}

static jint JNICALL fast_reference_seen(jvmtiHeapReferenceKind kind,
                                        const jvmtiHeapReferenceInfo *info,
                                        jlong class_tag, jlong referrer_class_tag,
                                        jlong size, jlong *tag_ptr,
                                        jlong *referrer_tag_ptr, jint length,
                                        void *user_data) {
    FastContext *ctx = (FastContext *)user_data;
    if (GetTickCount64() > ctx->deadline) {
        return JVMTI_VISIT_ABORT;
    }
    if (tag_ptr != NULL && *tag_ptr >= ctx->first_target && *tag_ptr <= ctx->last_target) {
        if (referrer_tag_ptr != NULL) {
            if (*referrer_tag_ptr == 0) {
                *referrer_tag_ptr = ctx->next_tag++;
            }
            fast_add_tag(ctx, *referrer_tag_ptr);
        }
    }
    return JVMTI_VISIT_OBJECTS;
}

JNIEXPORT jobjectArray JNICALL Java_wakaba_hiiro_fuckrainmelody_util_NativeRefs_findReferrers0
        (JNIEnv *env, jclass cls, jobjectArray targets) {
    jvmtiEnv *j = jvmti(env);
    if (j == NULL || targets == NULL) {
        return NULL;
    }
    jsize target_count = (*env)->GetArrayLength(env, targets);
    if (target_count <= 0) {
        return NULL;
    }

    jlong base = InterlockedAdd64((volatile LONG64 *)&g_tag_base, 1048576L) - 1048576L;
    jlong last_target = base - 1;
    jlong next_tag = base;
    for (jsize i = 0; i < target_count; i++) {
        jobject target = (*env)->GetObjectArrayElement(env, targets, i);
        if (target != NULL) {
            (*j)->SetTag(j, target, next_tag);
            last_target = next_tag;
            next_tag++;
        }
        (*env)->DeleteLocalRef(env, target);
    }
    if (last_target < base) {
        return NULL;
    }

    FastContext ctx;
    memset(&ctx, 0, sizeof(ctx));
    ctx.first_target = base;
    ctx.last_target = last_target;
    ctx.next_tag = next_tag;
    ctx.deadline = GetTickCount64() + 6000;

    jvmtiHeapCallbacks callbacks;
    memset(&callbacks, 0, sizeof(callbacks));
    callbacks.heap_reference_callback = fast_reference_seen;
    jvmtiError err = (*j)->FollowReferences(j, 0, NULL, NULL, &callbacks, &ctx);
    if (err != JVMTI_ERROR_NONE || ctx.count == 0) {
        free(ctx.tags);
        if (err != JVMTI_ERROR_NONE) {
            return NULL;
        }
        jclass objectClass = (*env)->FindClass(env, "java/lang/Object");
        return (*env)->NewObjectArray(env, 0, objectClass, NULL);
    }

    jint object_count = 0;
    jobject *objects = NULL;
    jlong *tags_out = NULL;
    err = (*j)->GetObjectsWithTags(j, ctx.count, ctx.tags,
                                   &object_count, &objects, &tags_out);
    free(ctx.tags);
    if (err != JVMTI_ERROR_NONE) {
        return NULL;
    }

    jclass objectClass = (*env)->FindClass(env, "java/lang/Object");
    if (objectClass == NULL) {
        (*j)->Deallocate(j, (unsigned char *)objects);
        (*j)->Deallocate(j, (unsigned char *)tags_out);
        return NULL;
    }
    if ((*env)->PushLocalFrame(env, object_count + 16) < 0) {
        (*j)->Deallocate(j, (unsigned char *)objects);
        (*j)->Deallocate(j, (unsigned char *)tags_out);
        return NULL;
    }
    jobjectArray result = (*env)->NewObjectArray(env, object_count, objectClass, NULL);
    for (jint i = 0; i < object_count && result != NULL; i++) {
        (*env)->SetObjectArrayElement(env, result, i, objects[i]);
    }
    (*j)->Deallocate(j, (unsigned char *)objects);
    (*j)->Deallocate(j, (unsigned char *)tags_out);
    return (*env)->PopLocalFrame(env, result);
}

static jboolean read_field(JNIEnv *env, jclass owner, jobject holder,
                           jobject field, jboolean is_static, jobject *out) {
    jfieldID fid = (*env)->FromReflectedField(env, field);
    if (fid == NULL) {
        (*env)->ExceptionClear(env);
        return JNI_FALSE;
    }
    *out = is_static ? (*env)->GetStaticObjectField(env, owner, fid)
                     : (*env)->GetObjectField(env, holder, fid);
    if ((*env)->ExceptionCheck(env)) {
        (*env)->ExceptionClear(env);
        return JNI_FALSE;
    }
    return JNI_TRUE;
}

static jboolean write_field(JNIEnv *env, jclass owner, jobject holder,
                            jobject field, jboolean is_static, jobject value) {
    jfieldID fid = (*env)->FromReflectedField(env, field);
    if (fid == NULL) {
        (*env)->ExceptionClear(env);
        return JNI_FALSE;
    }
    if (is_static) {
        (*env)->SetStaticObjectField(env, owner, fid, value);
    } else {
        (*env)->SetObjectField(env, holder, fid, value);
    }
    if ((*env)->ExceptionCheck(env)) {
        (*env)->ExceptionClear(env);
        return JNI_FALSE;
    }
    return JNI_TRUE;
}

JNIEXPORT jobject JNICALL Java_wakaba_hiiro_fuckrainmelody_util_NativeRefs_readStatic
        (JNIEnv *env, jclass cls, jclass owner, jobject field) {
    jobject value = NULL;
    if (!read_field(env, owner, NULL, field, JNI_TRUE, &value)) {
        return NULL;
    }
    return value;
}

JNIEXPORT jobject JNICALL Java_wakaba_hiiro_fuckrainmelody_util_NativeRefs_readInstance
        (JNIEnv *env, jclass cls, jobject holder, jobject field) {
    jobject value = NULL;
    if (!read_field(env, NULL, holder, field, JNI_FALSE, &value)) {
        return NULL;
    }
    return value;
}

JNIEXPORT jboolean JNICALL Java_wakaba_hiiro_fuckrainmelody_util_NativeRefs_writeStatic
        (JNIEnv *env, jclass cls, jclass owner, jobject field, jobject value) {
    return write_field(env, owner, NULL, field, JNI_TRUE, value);
}

JNIEXPORT jboolean JNICALL Java_wakaba_hiiro_fuckrainmelody_util_NativeRefs_writeInstance
        (JNIEnv *env, jclass cls, jobject holder, jobject field, jobject value) {
    return write_field(env, NULL, holder, field, JNI_FALSE, value);
}
