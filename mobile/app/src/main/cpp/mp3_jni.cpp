#include <jni.h>
#include <lame/lame.h>

// LAME 静态库（com.fpliu.ndk.pkg.prefab.android.21:lame）的 JNI 包一层：
// 手机系统里没有 MP3 编码器，这里把开源 LAME 编进 apk，真正输出 .mp3。
extern "C" {

JNIEXPORT jlong JNICALL
Java_com_smarttoolbox_app_Mp3Encoder_nInit(JNIEnv *env, jclass clz, jint sr, jint ch, jint kbps) {
    lame_t g = lame_init();
    if (!g) return 0;
    lame_set_in_samplerate(g, sr);
    lame_set_out_samplerate(g, sr);
    lame_set_num_channels(g, ch);
    lame_set_mode(g, ch == 1 ? MONO : JOINT_STEREO);
    lame_set_brate(g, kbps);
    lame_set_quality(g, 2);
    if (lame_init_params(g) < 0) {
        lame_close(g);
        return 0;
    }
    return (jlong) g;
}

JNIEXPORT jint JNICALL
Java_com_smarttoolbox_app_Mp3Encoder_nEncode(JNIEnv *env, jclass clz, jlong h,
                                            jbyteArray pcm, jint len, jbyteArray out) {
    lame_t g = (lame_t) h;
    if (!g || len <= 0) return 0;
    jbyte *pin = env->GetByteArrayElements(pcm, nullptr);
    jbyte *pout = env->GetByteArrayElements(out, nullptr);
    int cap = env->GetArrayLength(out);
    short *s = (short *) pin;
    int ch = lame_get_num_channels(g);
    int frames = len / 2 / ch;
    int n;
    if (ch == 1) {
        n = lame_encode_buffer(g, s, s, frames, (unsigned char *) pout, cap);
    } else {
        n = lame_encode_buffer_interleaved(g, s, frames, (unsigned char *) pout, cap);
    }
    env->ReleaseByteArrayElements(pcm, pin, JNI_ABORT);
    env->ReleaseByteArrayElements(out, pout, 0);
    return n < 0 ? 0 : n;
}

JNIEXPORT jint JNICALL
Java_com_smarttoolbox_app_Mp3Encoder_nFlush(JNIEnv *env, jclass clz, jlong h, jbyteArray out) {
    lame_t g = (lame_t) h;
    if (!g) return 0;
    jbyte *pout = env->GetByteArrayElements(out, nullptr);
    int cap = env->GetArrayLength(out);
    int n = lame_encode_flush(g, (unsigned char *) pout, cap);
    env->ReleaseByteArrayElements(out, pout, 0);
    return n < 0 ? 0 : n;
}

JNIEXPORT void JNICALL
Java_com_smarttoolbox_app_Mp3Encoder_nClose(JNIEnv *env, jclass clz, jlong h) {
    if (h) lame_close((lame_t) h);
}

}  // extern "C"
