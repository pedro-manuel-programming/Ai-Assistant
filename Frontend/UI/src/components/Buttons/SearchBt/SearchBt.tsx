import { Search } from "lucide-react";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
  DialogTrigger,
} from "@/components/ui/dialog";
import SearchPopup from "./SearchPopup";
import { useState } from "react";

export default function SearchBt() {
  const [open, setOpen] = useState(false);
  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger
        render={
          <Button
            aria-label="Search"
            size="icon-lg"
            className="rounded-xl border border-[#e6dfd2] bg-[#fffdf8]/90 text-[#665b50] shadow-sm transition-all duration-200 hover:border-[#c7b7ff] hover:bg-[#f2efff] hover:text-[#3f3475] hover:shadow-md active:scale-[0.95]"
          >
            <Search />
          </Button>
        }
      />
      <DialogContent className="h-[560px] w-[560px] max-h-[92dvh] max-w-[calc(100vw-2rem)] grid-rows-[auto_minmax(0,1fr)] overflow-hidden">
        <DialogHeader>
          <DialogTitle>Search</DialogTitle>
          <DialogDescription>Search your labs and conversations.</DialogDescription>
        </DialogHeader>
        <SearchPopup onSelect={() => setOpen(false)} />
      </DialogContent>
    </Dialog>
  );
}
