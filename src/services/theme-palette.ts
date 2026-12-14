export const themes = [
  { id: "jade", name: "松石青", accent: "#087570", sky: "#DDF5EF", foam: "#DAF3EC", ink: "#124D4D" },
  { id: "blue", name: "海湾蓝", accent: "#2865B3", sky: "#E2F0FF", foam: "#E2EEFF", ink: "#1D426D" },
  { id: "iris", name: "鸢尾紫", accent: "#6851BF", sky: "#EEE9FF", foam: "#EEE8FF", ink: "#44347D" },
  { id: "rose", name: "蔷薇粉", accent: "#B34268", sky: "#FFE7EF", foam: "#FCE3ED", ink: "#742444" },
  { id: "forest", name: "青苔绿", accent: "#46733F", sky: "#E9F4DA", foam: "#E6F2DA", ink: "#2A532B" },
  { id: "sunset", name: "落霞橙", accent: "#AB5123", sky: "#FFEDDD", foam: "#FEE7D6", ink: "#733A20" },
];

export type Choice = { id: string; week: string; weekly: boolean };

export function themeForWeek(saved: Partial<Choice>, monday: string, random = Math.random): Choice {
  const valid = themes.some(t => t.id === saved.id);
  if (valid && (saved.weekly === false || saved.week === monday))
    return { id: saved.id!, week: monday, weekly: saved.weekly !== false };
  const candidates = themes.filter(t => t.id !== saved.id);
  return { id: candidates[Math.floor(random() * candidates.length)].id, week: monday, weekly: true };
}
