#include <jni.h>
#include <stdio.h>
#include <string.h>

/* 이름 규칙: Java_<클래스>_<메서드> — javac -h 가 만든 Native.h 와 같아야 해요 */
JNIEXPORT jint JNICALL Java_Native_add(JNIEnv *env, jclass cls, jint a, jint b) { return a + b; }

JNIEXPORT jlong JNICALL Java_Native_sumCopy(JNIEnv *env, jclass cls, jintArray arr) {
    jsize n = (*env)->GetArrayLength(env, arr);
    jint *p = (*env)->GetIntArrayElements(env, arr, NULL);       /* JVM이 복사본을 줄 수도 있음 */
    jlong s = 0;
    for (jsize i = 0; i < n; i++) s += p[i];
    (*env)->ReleaseIntArrayElements(env, arr, p, JNI_ABORT);      /* 바꾼 게 없으니 되돌려 쓰지 않음 */
    return s;
}

JNIEXPORT jboolean JNICALL Java_Native_elementsAreCopy(JNIEnv *env, jclass cls, jintArray arr) {
    jboolean isCopy = JNI_FALSE;
    jint *p = (*env)->GetIntArrayElements(env, arr, &isCopy);
    (*env)->ReleaseIntArrayElements(env, arr, p, JNI_ABORT);
    return isCopy;
}

JNIEXPORT jlong JNICALL Java_Native_sumCritical(JNIEnv *env, jclass cls, jintArray arr) {
    jsize n = (*env)->GetArrayLength(env, arr);
    jint *p = (*env)->GetPrimitiveArrayCritical(env, arr, NULL);  /* 이 사이에는 JNI 호출·긴 작업 금지 */
    jlong s = 0;
    for (jsize i = 0; i < n; i++) s += p[i];
    (*env)->ReleasePrimitiveArrayCritical(env, arr, p, JNI_ABORT);
    return s;
}

JNIEXPORT jstring JNICALL Java_Native_greet(JNIEnv *env, jclass cls, jstring name) {
    const char *s = (*env)->GetStringUTFChars(env, name, NULL);   /* 수정된 UTF-8 바이트 */
    char buf[256];
    snprintf(buf, sizeof buf, "C가 받은 이름: %s (%zu바이트)", s, strlen(s));
    (*env)->ReleaseStringUTFChars(env, name, s);
    return (*env)->NewStringUTF(env, buf);                         /* 자바 String 객체를 새로 만듦 */
}

JNIEXPORT void JNICALL Java_Native_callBack(JNIEnv *env, jclass cls, jobject r) {
    jclass rc = (*env)->GetObjectClass(env, r);
    jmethodID run = (*env)->GetMethodID(env, rc, "run", "()V");  /* 메서드를 이름·디스크립터로 찾기 */
    (*env)->CallVoidMethod(env, r, run);
}

JNIEXPORT void JNICALL Java_Native_throwIt(JNIEnv *env, jclass cls) {
    jclass ex = (*env)->FindClass(env, "java/lang/IllegalStateException");
    (*env)->ThrowNew(env, ex, "C에서 던진 예외");                  /* 던지는 '표시'만 — C 함수는 계속 실행됨 */
}

JNIEXPORT jint JNICALL Java_Native_crash(JNIEnv *env, jclass cls) {
    volatile int *p = NULL;
    return *p;                                                    /* 세그먼트 폴트 — JVM 전체가 죽음 */
}
