#include <jni.h>
#include <dlfcn.h>
#include <android/log.h>
#include <cstdbool>
#include <cstdint>
#include <mutex>
#include <string>

#define LOG_TAG "QuickProxyJNI"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

using RunWithCliArgsFn = int (*)(
    const char *cli_args,
    unsigned short tun_mtu,
    bool packet_information
);

using StopFn = int (*)();

std::mutex g_lib_mutex;
void *g_handle = nullptr;
RunWithCliArgsFn g_run_fn = nullptr;
StopFn g_stop_fn = nullptr;
std::string g_last_error;

bool ensureLibraryLoaded() {
    std::lock_guard<std::mutex> lock(g_lib_mutex);
    if (g_run_fn != nullptr && g_stop_fn != nullptr) {
        return true;
    }

    // Prefer already-loaded library from System.loadLibrary("tun2proxy")
    g_handle = dlopen("libtun2proxy.so", RTLD_NOW | RTLD_NOLOAD);
    if (!g_handle) {
        g_handle = dlopen("libtun2proxy.so", RTLD_NOW);
    }
    if (!g_handle) {
        const char *err = dlerror();
        g_last_error = err ? err : "dlopen(libtun2proxy.so) failed";
        LOGE("Failed to load libtun2proxy.so: %s", g_last_error.c_str());
        return false;
    }

    g_run_fn = reinterpret_cast<RunWithCliArgsFn>(dlsym(g_handle, "tun2proxy_run_with_cli_args"));
    g_stop_fn = reinterpret_cast<StopFn>(dlsym(g_handle, "tun2proxy_stop"));

    if (!g_run_fn || !g_stop_fn) {
        const char *err = dlerror();
        g_last_error = err ? err : "dlsym(tun2proxy_run_with_cli_args / tun2proxy_stop) failed";
        LOGE("Failed to resolve tun2proxy symbols: %s", g_last_error.c_str());
        g_run_fn = nullptr;
        g_stop_fn = nullptr;
        return false;
    }

    g_last_error.clear();
    LOGI("libtun2proxy.so symbols resolved successfully");
    return true;
}

const char *dnsArgForStrategy(int strategy) {
    switch (strategy) {
        case 1:
            return "over-tcp";
        case 2:
            return "direct";
        default:
            return "virtual";
    }
}

std::string shellQuote(const std::string &value) {
    std::string out = "'";
    for (char c : value) {
        if (c == '\'') {
            out += "'\\''";
        } else {
            out += c;
        }
    }
    out += "'";
    return out;
}

} // namespace

extern "C" JNIEXPORT jboolean JNICALL
Java_com_quickproxy_app_vpn_Tun2ProxyBridge_isCoreAvailable(
    JNIEnv * /*env*/,
    jobject /*thiz*/
) {
    return ensureLibraryLoaded() ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_quickproxy_app_vpn_Tun2ProxyBridge_getLastError(
    JNIEnv *env,
    jobject /*thiz*/
) {
    std::lock_guard<std::mutex> lock(g_lib_mutex);
    return env->NewStringUTF(g_last_error.c_str());
}

extern "C" JNIEXPORT jint JNICALL
Java_com_quickproxy_app_vpn_Tun2ProxyBridge_nativeRun(
    JNIEnv *env,
    jobject /*thiz*/,
    jstring proxyUrl,
    jint tunFd,
    jint mtu,
    jint dnsStrategy
) {
    if (!ensureLibraryLoaded()) {
        return -100;
    }

    const char *url = env->GetStringUTFChars(proxyUrl, nullptr);
    if (!url) {
        return -101;
    }

    std::string cliArgs = "tun2proxy-bin --tun-fd=" + std::to_string(tunFd) +
        " --close-fd-on-drop=false" +
        " --proxy=" + shellQuote(url) +
        " --dns=" + dnsArgForStrategy(dnsStrategy) +
        " --dns-addr=8.8.8.8" +
        " --verbosity=warn";

    env->ReleaseStringUTFChars(proxyUrl, url);

    LOGI("Starting tun2proxy (mtu=%d, fd=%d, dns=%s)", mtu, tunFd, dnsArgForStrategy(dnsStrategy));

    int result = g_run_fn(
        cliArgs.c_str(),
        static_cast<unsigned short>(mtu),
        false
    );

    LOGI("tun2proxy exited with code %d", result);
    return result;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_quickproxy_app_vpn_Tun2ProxyBridge_nativeStop(
    JNIEnv * /*env*/,
    jobject /*thiz*/
) {
    if (!g_stop_fn) {
        return 0;
    }
    LOGI("Stopping tun2proxy");
    return g_stop_fn();
}
