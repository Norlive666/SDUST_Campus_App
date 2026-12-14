<template>
  <van-dialog v-model:show="store.visible" :show-confirm-button="false" :close-on-popstate="!busy"
      :close-on-click-overlay="false" class="android-update">
    <section v-if="item" class="upgrade">
      <header>
        <span class="upgrade-icon"><van-icon name="upgrade" /></span>
        <div><h2>发现新版本</h2><p>v{{ item.currentVersion }} → v{{ item.version }}<template v-if="item.size"> · {{ formatSize(item.size) }}</template></p></div>
      </header>
      <div class="notes">{{ item.notes || "新版山科小站已发布。" }}</div>
      <div v-if="downloading" class="meter" aria-live="polite">
        <div><span>{{ progress.source || "正在连接下载源" }}</span><strong>{{ percent === null ? "下载中" : percent + "%" }}</strong></div>
        <progress :value="percent ?? undefined" max="100" aria-label="安装包下载进度" />
        <small>{{ formatSize(progress.bytes) }}{{ progress.total ? " / " + formatSize(progress.total) : "" }}</small>
      </div>
      <p v-if="error" class="failure" role="alert">{{ error }}</p>
      <p v-else-if="waiting" role="status">请允许山科小站安装应用，返回后将继续安装。</p>
      <p v-else-if="cached && !downloading">安装包已下载，通过校验后可直接安装。</p>
      <p v-else-if="!item.downloadUrl">请到发布页选择适合设备的安装包。</p>
      <van-button v-if="downloading" block round :disabled="cancelling" @click="cancel">{{ cancelling ? "正在取消…" : "取消下载" }}</van-button>
      <van-button v-else-if="item.downloadUrl" block round type="primary" :loading="busy" @click="start">
        {{ cached ? (waiting ? "打开安装权限设置" : "立即安装") : error ? "重新下载" : "下载并安装" }}
      </van-button>
      <div v-if="!downloading" class="links">
        <button v-if="item.downloadUrl" :disabled="busy" @click="open(item.downloadUrl, true)">浏览器下载</button>
        <button :disabled="busy" @click="open(item.releaseUrl, false)">查看发布页</button>
        <button :disabled="busy" @click="store.visible = false">稍后再说</button>
      </div>
    </section>
  </van-dialog>
</template>
<script setup lang="ts">
import { computed, ref, watch, onUnmounted } from "vue";
import { App } from "@capacitor/app";
import { registerPlugin, type PluginListenerHandle } from "@capacitor/core";
import { useUpdateStore } from "../stores/update";
import { openUpdateUrl } from "../services/app-update";

type Asset = { url: string; version: string; size: number; sha256: string };
type Progress = { source: string; bytes: number; total: number };
const native = registerPlugin<{
  status(asset: Asset): Promise<{ cached: boolean; allowed: boolean }>;
  install(asset: Asset): Promise<{ waiting: boolean }>;
  download(asset: Asset): Promise<void>;
  cancel(): Promise<void>;
  addListener(name: "progress", listener: (event: Progress) => void): Promise<PluginListenerHandle>;
}>("CampusUpdate");
const store = useUpdateStore();
const item = computed(() => store.update);
const asset = computed<Asset>(() => ({
  url: item.value?.downloadUrl || "", version: item.value?.version || "",
  size: item.value?.size || 0, sha256: item.value?.sha256 || "",
}));
const cached = ref(false), busy = ref(false), downloading = ref(false), cancelling = ref(false), waiting = ref(false);
const error = ref("");
const progress = ref<Progress>({ source: "", bytes: 0, total: 0 });
const percent = computed(() => progress.value.total > 0 ? Math.min(100, Math.floor(100 * progress.value.bytes / progress.value.total)) : null);
function formatSize(bytes: number) {
  return bytes >= 1048576 ? (bytes / 1048576).toFixed(1) + " MB" : Math.ceil(bytes / 1024) + " KB";
}
watch(() => store.visible, async visible => {
  waiting.value = cached.value = false;
  error.value = "";
  if (!visible || !asset.value.url) return;
  const current = asset.value;
  try {
    const status = await native.status(current);
    if (current === asset.value && !busy.value) cached.value = status.cached;
  } catch { /* A fresh download and external fallback are still available. */ }
}, { immediate: true });
async function install() {
  waiting.value = (await native.install(asset.value)).waiting;
}
async function start() {
  if (busy.value) return;
  busy.value = true;
  error.value = "";
  waiting.value = cancelling.value = false;
  let listener: PluginListenerHandle | undefined;
  try {
    if (!cached.value) {
      progress.value = { source: "", bytes: 0, total: asset.value.size };
      listener = await native.addListener("progress", value => { progress.value = value; });
      downloading.value = true;
      await native.download(asset.value);
      cached.value = true;
      downloading.value = false;
    }
    if (!cancelling.value && store.visible) await install();
  } catch (e) {
    if (!cancelling.value) error.value = e instanceof Error ? e.message : "更新失败，请重试";
    if (cached.value) cached.value = (await native.status(asset.value).catch(() => ({ cached: false }))).cached;
  } finally {
    downloading.value = busy.value = cancelling.value = false;
    void listener?.remove();
  }
}
async function cancel() {
  cancelling.value = true;
  try { await native.cancel(); } catch { cancelling.value = false; error.value = "取消失败，请重试"; }
}
const resume = App.addListener("appStateChange", async ({ isActive }) => {
  if (!isActive || !store.visible || !waiting.value || busy.value) return;
  const state = await native.status(asset.value).catch(() => null);
  if (state?.allowed && waiting.value && store.visible) {
    cached.value = state.cached;
    waiting.value = false;
    if (state.cached) await start();
  }
});
onUnmounted(() => { void resume.then(handle => handle.remove()); });
async function open(url: string, mirror: boolean) {
  try { await openUpdateUrl(url, mirror); } catch { error.value = "打开链接失败，请稍后重试"; }
}
</script>
<style scoped>
.upgrade { padding: 24px 22px 12px; text-align: left; max-height: 85vh; overflow-y: auto; }
header, .links, .meter div { display: flex; align-items: center; justify-content: space-between; }
header { justify-content: flex-start; gap: 14px; }
.upgrade-icon { display:grid; place-items:center; width:46px; height:46px; color:var(--sea); background:var(--foam); border-radius:16px; font-size:26px; }
h2 { margin: 0; font-size: 19px; }
p, small { color:#536e72; font-size:12px; line-height:1.6; }
header p { margin:4px 0 0; }
.notes { margin:20px 0; white-space:pre-wrap; overflow-wrap:anywhere; font-size:14px; color:#354f55; line-height:1.75; max-height:30vh; overflow-y:auto; }
.meter { color:var(--sea); font-size:13px; margin-bottom:16px; }
progress { display:block; width:100%; height:8px; accent-color:var(--sea); margin:9px auto 6px; }
.failure { color:#b3402c; }
.links { gap:6px; margin-top:6px; }
button:not(.van-button) { background:none; color:#416364; border:0; padding:0; font-size:12px; min-height:44px; }
</style>
