import LabPicker from "../../input/lab_picker/lab_picker/LabPicker.jsx";
import ChatList from "../../input/chat_list/ChatList.jsx";
import ChatCreateButton from "../../input/chat_create/ChatCreateButton.jsx";
import ChatSearchPopup from "../../popups/chat_search_popup/ChatSearchPopup.jsx";
import SettingsPopup from "../../popups/settings_popup/SettingsPopup.jsx";
import { useEffect, useState } from "react";
import {
  LuFlaskConical,
  LuPanelLeftClose,
  LuPanelLeftOpen,
  LuSearch,
  LuLogOut,
  LuSettings,
} from "react-icons/lu";

export default function LeftSection({
  api,
  userData,
  localData,
  theme,
  onThemeChange,
  notifications,
  onNotificationSolved,
  onLogout,
}) {
  const [searchOpen, setSearchOpen] = useState(false);
  const [settingsOpen, setSettingsOpen] = useState(false);
  const [compact, setCompact] = useState(false);
  const [ultraCompact, setUltraCompact] = useState(false);
  const [panelHovered, setPanelHovered] = useState(false);

  useEffect(() => {
    if (!compact || ultraCompact || panelHovered) return undefined;
    const timeout = window.setTimeout(() => setUltraCompact(true), 5000);
    return () => window.clearTimeout(timeout);
  }, [compact, panelHovered, ultraCompact]);

  return (
    <aside
      className={`left-block ${compact ? "left-block-compact" : ""} ${ultraCompact ? "left-block-ultra-compact" : ""}`}
      onMouseEnter={() => {
        setPanelHovered(true);
        if (ultraCompact) setUltraCompact(false);
      }}
      onMouseLeave={() => setPanelHovered(false)}
    >
      {ultraCompact ? (
        <button
          type="button"
          aria-label="Show compact sidebar"
          onClick={() => setUltraCompact(false)}
          onMouseEnter={() => setUltraCompact(false)}
          className="icon-button ultra-compact-trigger"
        >
          <LuPanelLeftOpen aria-hidden="true" />
        </button>
      ) : (
        <>
          {!compact && (
        <div className="left-block-tools">
          {!compact && (
            <LabPicker api={api} userData={userData} localData={localData} />
          )}
          <span className="left-block-divider" aria-hidden="true" />
          {!compact && (
            <div className="left-block-actions">
              <button
                type="button"
                aria-label="Search chats"
                onClick={() => setSearchOpen((open) => !open)}
                className="icon-button"
              >
                <LuSearch aria-hidden="true" />
              </button>
              <button
                type="button"
                aria-label={compact ? "Expand sidebar" : "Compact sidebar"}
                onClick={() => setCompact((value) => !value)}
                className="icon-button"
              >
                {compact ? (
                  <LuPanelLeftOpen aria-hidden="true" />
                ) : (
                  <LuPanelLeftClose aria-hidden="true" />
                )}
              </button>
            </div>
          )}
        </div>
      )}
      {searchOpen && (
        <ChatSearchPopup
          localData={localData}
          onClose={() => setSearchOpen(false)}
        />
      )}
      {!compact && (
        <>
          <ChatCreateButton
            api={api}
            userData={userData}
            localData={localData}
          />
          <ChatList api={api} userData={userData} localData={localData} />
        </>
      )}
      {compact && (
        <div className="compact-toolbar">
          <button
            type="button"
            aria-label="Expand sidebar"
            onClick={() => setCompact(false)}
            className="icon-button"
          >
            <LuPanelLeftOpen aria-hidden="true" />
          </button>
          <button
            type="button"
            aria-label="Search chats"
            onClick={() => setSearchOpen((open) => !open)}
            className="icon-button"
          >
            <LuSearch aria-hidden="true" />
          </button>
          <button
            type="button"
            aria-label="Open lab picker"
            onClick={() => setCompact(false)}
            className="icon-button"
          >
            <LuFlaskConical aria-hidden="true" />
          </button>
          <ChatCreateButton
            api={api}
            userData={userData}
            localData={localData}
            compact
          />
        </div>
      )}
      <div className={`user-card ${compact ? "user-card-compact" : ""}`}>
        {!compact && (
          <div className="min-w-0">
            <p className="user-card-label">Signed in as</p>
            <p className="truncate text-xs text-[var(--color-text)]">
              {userData.email}
            </p>
          </div>
        )}
        <div className="flex items-center gap-1">
          <button
            type="button"
            onClick={onLogout}
            aria-label="Log out"
            title="Log out"
            className="icon-button"
          >
            <LuLogOut aria-hidden="true" />
          </button>
          <button
            type="button"
            onClick={() => setSettingsOpen(true)}
            aria-label="Open settings"
            title="Settings"
            className="icon-button"
          >
            <LuSettings aria-hidden="true" />
          </button>
        </div>
      </div>
      {settingsOpen && (
        <SettingsPopup
          api={api}
          email={userData.email}
          userId={userData.userId}
          userData={userData}
          localData={localData}
          theme={theme}
          onThemeChange={onThemeChange}
          onClose={() => setSettingsOpen(false)}
        />
      )}
        </>
      )}
    </aside>
  );
}
