import { ref } from "vue";
import { Capacitor } from "@capacitor/core";
import { StatusBar } from "@capacitor/status-bar";
import { mondayOf } from "./teaching-week";
import { themes, themeForWeek, type Choice } from "./theme-palette";
export { themes };
export const android = Capacitor.getPlatform() === "android";
export const theme = ref(themes[0]);
export const weekly = ref(true);
const key = "campus_android_theme";
let week = "";

function apply(choice: Choice, updateBar = true) {
  week = choice.week;
  weekly.value = choice.weekly;
  theme.value = themes.find(t => t.id === choice.id) || themes[0];
  const root = document.documentElement;
  root.classList.add("campus-android");
  const { accent, sky, foam, ink } = theme.value;
  for (const [name, value] of Object.entries({ sea: accent, sky, foam, ink }))
    root.style.setProperty("--" + name, value);
  try { localStorage.setItem(key, JSON.stringify(choice)); } catch {}
  if (updateBar) void StatusBar.setBackgroundColor({ color: sky }).catch(() => {});
}

export function refreshTheme() {
  if (!android || !weekly.value) return;
  const monday = mondayOf(new Date());
  if (week !== monday) apply(themeForWeek({ id: theme.value.id, week }, monday));
}
export function chooseTheme(id: string) {
  if (android) apply({ id, week: mondayOf(new Date()), weekly: false });
}
export function toggleWeekly(enabled: boolean) {
  if (!android) return;
  // Re-enabling random mode picks a new color immediately, then holds it until Monday.
  const monday = mondayOf(new Date());
  if (enabled) apply(themeForWeek({ id: theme.value.id }, monday));
  else chooseTheme(theme.value.id);
}
if (android) {
  let saved: Partial<Choice> = {};
  try { saved = JSON.parse(localStorage.getItem(key) || "{}") || {}; } catch {}
  apply(themeForWeek(saved, mondayOf(new Date())), false);
}
