import { LogOut, UserRound } from "lucide-react";
import { Button } from "@/components/ui/button";

interface Props { email?: string; userId: number | null; onLogout: () => void }

export default function GlobalUserSettings({ email, userId, onLogout }: Props) {
  return <><SectionHeader icon={<UserRound className="size-7" />} title="User Data" description="Manage your account information and identity." /><section className="space-y-4 rounded-2xl border border-[#e6dfd2] bg-[#fffdf8] p-5 shadow-sm"><div><p className="text-xs text-[#83786c]">Email</p><p className="truncate text-sm text-[#29252d]">{email || "Not available"}</p></div><div><p className="text-xs text-[#83786c]">User ID</p><p className="text-sm text-[#29252d]">{userId ?? "Not available"}</p></div><div className="border-t border-[#e6dfd2] pt-4"><Button type="button" variant="outline" onClick={onLogout} className="rounded-xl border-red-200 text-red-600 hover:bg-red-50 hover:text-red-700"><LogOut className="size-4" />Log out</Button></div></section></>;
}

export function SectionHeader({ icon, title, description }: { icon: React.ReactNode; title: string; description: string }) {
  return <div className="mb-6"><div className="flex items-center gap-3 text-[#6f5fa8]">{icon}<h1 className="text-2xl font-semibold text-[#4b3f72]">{title}</h1></div><p className="mt-2 text-sm text-[#83786c]">{description}</p></div>;
}
