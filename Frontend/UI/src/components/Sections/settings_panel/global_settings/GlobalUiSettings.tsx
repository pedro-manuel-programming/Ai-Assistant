import { Monitor } from "lucide-react";
import ThemeToggle from "@/components/Buttons/ThemeToggle/ThemeToggle";
import { SectionHeader } from "./GlobalUserSettings";

export default function GlobalUiSettings() {
  return <><SectionHeader icon={<Monitor className="size-7" />} title="UI" description="Customize the appearance and theme." /><section className="rounded-2xl border border-[#e6dfd2] bg-[#fffdf8] p-5 shadow-sm"><div className="flex items-center justify-between gap-4 text-sm text-[#29252d]"><span>Light / dark mode</span><ThemeToggle /></div></section></>;
}
