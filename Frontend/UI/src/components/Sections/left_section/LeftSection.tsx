import {
  Sidebar,
  SidebarContent,
  SidebarFooter,
  SidebarHeader,
  SidebarTrigger,
} from "@/components/ui/sidebar";
import LabBt from "@/components/Buttons/LabBt/LabBt";
import SearchBt from "@/components/Buttons/SearchBt/SearchBt";
import ChatList from "@/components/DropDown/ChatList/ChatList";
import NewChat from "@/components/Buttons/NewChat/NewChat";
import FooterCard from "@/components/Card/UserFooterCard/FooterCard";

export default function LeftSection() {
  return (
    <Sidebar
      collapsible="icon"
      variant="floating"
      className="h-dvh p-2.5 [&_[data-slot=sidebar-inner]]:rounded-2xl [&_[data-slot=sidebar-inner]]:shadow-sm"
    >
      <div className="flex w-full min-w-0 flex-row items-center justify-center gap-2 p-2 group-data-[collapsible=icon]:flex-col group-data-[collapsible=icon]:gap-2 
      group-data-[collapsible=icon]:p-1">
        <SidebarHeader className="min-w-0 p-0 group-data-[collapsible=icon]:items-center">
          <SidebarTrigger
            size="icon-lg"
            className="rounded-xl border border-border bg-popover text-foreground shadow-sm transition-all duration-200 hover:border-ring hover:bg-accent hover:text-accent-foreground hover:shadow-md active:scale-[0.95] [&_svg]:size-5"
          />
        </SidebarHeader>
        <div className="min-w-0 max-w-full flex-1 group-data-[collapsible=icon]:w-9 group-data-[collapsible=icon]:flex-none">
          <LabBt />
        </div>
        <SearchBt />
      </div>
      
      <SidebarContent className="group-data-[collapsible=icon]:flex-col">
        <div className="w-full min-w-0 p-2 group-data-[collapsible=icon]:flex group-data-[collapsible=icon]:flex-col group-data-[collapsible=icon]:items-center">
          <NewChat/>
          <div className="group-data-[collapsible=icon]:hidden">
            <ChatList />
          </div>
        </div>
      </SidebarContent>
      <SidebarFooter className="border-t border-border p-2 group-data-[collapsible=icon]:items-center">
        <FooterCard />
      </SidebarFooter>
    </Sidebar>
  );
}
