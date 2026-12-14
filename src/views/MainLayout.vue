<template>
  <div class="main-layout">
    <router-view v-if="!android" />
    <div v-else class="tab-content">
      <router-view v-slot="{ Component, route }">
        <Transition name="tab" @before-leave="hideOldTab">
          <component :is="Component" :key="route.path" />
        </Transition>
      </router-view>
    </div>

    <van-tabbar
      route
      fixed
      safe-area-inset-bottom
      active-color="var(--sea, #6d5dd3)"
      inactive-color="#989daf"
      class="bottom-tabbar"
    >
      <van-tabbar-item replace to="/timetable" icon="calendar-o">
        课表
      </van-tabbar-item>
      <van-tabbar-item replace to="/grade" icon="bar-chart-o">
        成绩
      </van-tabbar-item>
      <van-tabbar-item replace to="/exam" icon="underway-o">
        考试
      </van-tabbar-item>
      <van-tabbar-item replace to="/profile" icon="user-o">
        我的
      </van-tabbar-item>
    </van-tabbar>
  </div>
</template>

<script setup lang="ts">
import { android } from "../services/android-theme";
function hideOldTab(page: Element) {
  page.setAttribute("inert", "");
  page.setAttribute("aria-hidden", "true");
}
</script>

<style scoped>
.main-layout {
  min-height: 100dvh;
  max-width: 960px;
  margin: 0 auto;
  box-sizing: border-box;
}
.tab-content {
  position: relative;
  overflow: clip;
}
.tab-enter-active {
  transition: opacity 180ms ease-out, transform 180ms cubic-bezier(.2, 0, 0, 1);
}
.tab-enter-from {
  opacity: 0;
  transform: translateY(clamp(12px, 3.33dvh, 28px));
}
.tab-leave-active {
  position: absolute;
  inset: 0 0 auto;
  pointer-events: none;
  transition: opacity 110ms ease-in;
}
.tab-leave-to {
  opacity: 0;
}
@media (prefers-reduced-motion: reduce) {
  .tab-enter-active, .tab-leave-active { transition: none; }
  .tab-enter-from { transform: none; }
}
.bottom-tabbar {
  left: 50%;
  transform: translateX(-50%);
  width: 100%;
  max-width: 960px;
  height: 62px;
  border-top: 1px solid #e9eaf2;
  background: rgba(255, 255, 255, 0.97);
  box-shadow: 0 -4px 24px #28224704;
}
.bottom-tabbar :deep(.van-tabbar-item) {
  gap: 3px;
  background: transparent;
}
.bottom-tabbar :deep(.van-tabbar-item__icon) {
  font-size: 22px;
  margin-bottom: 3px;
  padding: 3px 16px;
  border-radius: 12px;
}
.bottom-tabbar :deep(.van-tabbar-item--active .van-tabbar-item__icon) {
  background: #eeebfc;
}
.bottom-tabbar :deep(.van-tabbar-item__text) {
  font-size: 11px;
  font-weight: 600;
}
</style>
