import { TooltipProvider } from "@/components/ui/tooltip";
import { SidebarProvider } from "@/components/ui/sidebar";
import CenterSection from "./components/Sections/center_section/CenterSection";
import LeftSection from "./components/Sections/left_section/LeftSection";
import LoginPage from "./components/Auth/LoginPage";
import { useApp } from "./logic/AppContext";
import NotificationCenter from "./components/notifications/NotificationCenter";

export default function App() {
  const { authentication } = useApp();

  if (!authentication.isAuthenticated) return <LoginPage />;
  const userId = authentication.session?.identity?.id;

  return (
    <TooltipProvider>
      <SidebarProvider>
        <div className="flex min-h-svh w-full">
          <LeftSection />
          <CenterSection />
          {userId != null && <NotificationCenter key={userId} userId={userId} />}
        </div>
      </SidebarProvider>
    </TooltipProvider>
  );
}
