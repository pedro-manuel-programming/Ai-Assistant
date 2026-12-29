import { Moon, Sun } from "lucide-react";
import { useEffect, useState } from "react";

type Theme = "light" | "dark";

export default function ThemeToggle() {
  const [theme, setTheme] = useState<Theme>(() => globalThis.localStorage?.getItem("harnness-theme") === "dark" ? "dark" : "light");
  useEffect(() => { document.documentElement.classList.toggle("dark", theme === "dark"); globalThis.localStorage?.setItem("harnness-theme", theme); }, [theme]);
  return <button type="button" role="switch" aria-checked={theme === "dark"} aria-label={`Switch to ${theme === "dark" ? "light" : "dark"} mode`} onClick={() => setTheme((current) => current === "dark" ? "light" : "dark")} className={`relative flex h-8 w-16 items-center rounded-full p-1 transition-colors ${theme === "dark" ? "bg-[#6f5fa8]" : "bg-[#d8cfc1]"}`}><span className={`grid size-6 place-items-center rounded-full bg-[#fffdf8] text-[#4b3f72] shadow-sm transition-transform ${theme === "dark" ? "translate-x-8" : "translate-x-0"}`}>{theme === "dark" ? <Moon className="size-3.5" /> : <Sun className="size-3.5" />}</span></button>;
}
