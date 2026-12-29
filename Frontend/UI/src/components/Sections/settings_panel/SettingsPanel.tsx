import { Settings } from "lucide-react";
import { useState, type ReactNode } from "react";

export interface SettingsPanelButton {
  id: string;
  label: string;
  description?: string;
  icon?: ReactNode;
}

export interface SettingsPanelSection {
  id: string;
  content: ReactNode;
}

interface SettingsPanelProps {
  title: string;
  description: string;
  buttons: SettingsPanelButton[];
  sections: SettingsPanelSection[];
}

export default function SettingsPanel({ title, description, buttons, sections }: SettingsPanelProps) {
  const [currentSectionId, setCurrentSectionId] = useState(buttons[0]?.id ?? "");
  const currentSection = sections.find((section) => section.id === currentSectionId);


  return (
    <div className="flex h-full min-h-0 w-full min-w-0 flex-col overflow-hidden rounded-2xl bg-muted text-foreground md:flex-row">
      <aside className="min-w-0 shrink-0 border-b border-border bg-popover p-3 md:w-60 md:overflow-y-auto md:border-r md:border-b-0 md:p-4">
          <div className="mb-3 flex items-center gap-3 px-2 py-2 pr-9 md:mb-6 md:pr-2">
            <Settings className="size-5 text-[#4b3f72]" strokeWidth={2.25} />
            <div className="min-w-0">
            <h2 className="truncate text-base font-semibold capitalize text-[#4b3f72]">{title}</h2>
            <p className="text-xs text-[#83786c]">{description}</p>
            </div>
          </div>

          <div className="flex gap-2 overflow-x-auto p-1 md:flex-col">
          {buttons.map((button) => (
            <button
              key={button.id}
              type="button"
              onClick={() => setCurrentSectionId(button.id)}
              aria-current={currentSectionId === button.id || undefined}
              className={`flex shrink-0 items-center gap-2 rounded-xl px-3 py-2.5 text-left transition-colors md:w-full md:gap-3 ${
                currentSectionId === button.id
                  ? "bg-[#d8cdfb] text-[#3f345f]"
                  : "text-[#665b50] hover:bg-[#f2efff]"
              }`}
            >
              <span className="grid size-5 shrink-0 place-items-center [&>svg]:size-4 [&>svg]:shrink-0">
                {button.icon}
              </span>
              <span className="min-w-0">
                <span className="block text-sm font-semibold">{button.label}</span>
                {button.description && (
                  <span className="mt-0.5 hidden truncate text-xs text-muted-foreground md:block">{button.description}</span>
                )}
              </span>
            </button>
          ))}
          </div>
      </aside>

      <main className="settings-scroll min-h-0 min-w-0 flex-1 overflow-y-auto overscroll-contain p-4 sm:p-7 lg:p-10">
        {currentSection?.content}
      </main>
    </div>
  );
}
