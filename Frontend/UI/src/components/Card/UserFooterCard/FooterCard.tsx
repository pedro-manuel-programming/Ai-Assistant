import { UserRound } from "lucide-react";
import { useApp } from "@/logic/AppContext";
import SettingsBt from "@/components/Buttons/SettingsBt/SettingsBt";

export default function FooterCard() {
  const { authentication } = useApp();
  const email = authentication.session?.identity?.email ?? "No email available";

  return (
    <footer className="flex w-full items-center gap-2.5 p-1.5 group-data-[collapsible=icon]:justify-center group-data-[collapsible=icon]:p-0">
      <div className="flex size-10 shrink-0 items-center justify-center rounded-full bg-accent text-accent-foreground ring-1 ring-ring/25 group-data-[collapsible=icon]:hidden">
        <UserRound className="size-5" strokeWidth={2.25} />
      </div>
      <div className="min-w-0 group-data-[collapsible=icon]:hidden">
        <p className="truncate text-sm font-medium text-[#4b3f72] dark:text-[#d8cdfb]">User account</p>
        <p className="truncate text-xs text-[#83786c] dark:text-[#b8aec8]">{email}</p>
      </div>
      <SettingsBt iconOnly />
    </footer>
  );
}
