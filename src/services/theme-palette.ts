// Pale fills for selection and cards, with darker foregrounds for small type.
export const themes = [
  { id: "jade", name: "松石青", accent: "#486F70", soft: "#F2F8F7", foam: "#E3F0EE", tint: "#BEDAD5", ink: "#36585A" },
  { id: "blue", name: "海湾蓝", accent: "#516C89", soft: "#F3F7FB", foam: "#E6EEF7", tint: "#C5D8EB", ink: "#3F5672" },
  { id: "iris", name: "鸢尾紫", accent: "#70628F", soft: "#F7F5FB", foam: "#EEEAF7", tint: "#D8CFEA", ink: "#584C74" },
  { id: "rose", name: "蔷薇粉", accent: "#895B70", soft: "#FCF6F8", foam: "#F6E9EE", tint: "#EACDD8", ink: "#75495D" },
  { id: "forest", name: "青苔绿", accent: "#5C704F", soft: "#F6F9F3", foam: "#EBF1E6", tint: "#CFDEC4", ink: "#465A40" },
  { id: "sunset", name: "落霞橙", accent: "#8A6147", soft: "#FCF7F3", foam: "#F7EDE4", tint: "#EBD3BF", ink: "#704B37" },
];

export type Choice = { id: string; week: string; weekly: boolean };

export function themeForWeek(saved: Partial<Choice>, monday: string, random = Math.random): Choice {
  const valid = themes.some(t => t.id === saved.id);
  if (valid && (saved.weekly === false || saved.week === monday))
    return { id: saved.id!, week: monday, weekly: saved.weekly !== false };
  const candidates = themes.filter(t => t.id !== saved.id);
  return { id: candidates[Math.floor(random() * candidates.length)].id, week: monday, weekly: true };
}
