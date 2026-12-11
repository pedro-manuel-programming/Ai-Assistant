import LabPicker from "../../input/lab_picker/LabPicker.jsx";
import ChatList from "../../input/chat_list/ChatList.jsx";
import ChatCreateButton from "../../input/chat_create/ChatCreateButton.jsx";
import LabCreateButton from "../../input/lab_picker/LabCreateButton.jsx";
import ChatSearchPopup from "../../input/chat_search/ChatSearchPopup.jsx";
import SettingsPopup from "./SettingsPopup.jsx";
import { useState } from "react";
import { LuFlaskConical, LuPanelLeftClose, LuPanelLeftOpen, LuSearch, LuSettings } from "react-icons/lu";

export default function LeftBlock({ api, userData, localData, theme, onThemeChange }){
    const [searchOpen, setSearchOpen] = useState(false);
    const [settingsOpen, setSettingsOpen] = useState(false);
    const [compact, setCompact] = useState(false);

    return(
        <aside className={`left-block ${compact ? "left-block-compact" : ""}`}>
            {!compact && <div className="left-block-tools">
                {!compact && <LabPicker api={api} userData={userData} localData={localData} />}
                {!compact && <div className="left-block-actions">
                    <button type="button" aria-label="Search chats" onClick={() => setSearchOpen(open => !open)} className="icon-button">
                        <LuSearch aria-hidden="true" />
                    </button>
                    <button type="button" aria-label={compact ? "Expand sidebar" : "Compact sidebar"} onClick={() => setCompact(value => !value)} className="icon-button">
                        {compact ? <LuPanelLeftOpen aria-hidden="true" /> : <LuPanelLeftClose aria-hidden="true" />}
                    </button>
                </div>}
            </div>}
            {searchOpen && <ChatSearchPopup localData={localData} onClose={() => setSearchOpen(false)} />}
            {!compact && <>
                <ChatCreateButton api={api} userData={userData} localData={localData} />
                <LabCreateButton api={api} userData={userData} localData={localData} />
                <ChatList api={api} userData={userData} localData={localData} />
            </>}
            {compact && <div className="compact-toolbar">
                <button type="button" aria-label="Expand sidebar" onClick={() => setCompact(false)} className="icon-button">
                    <LuPanelLeftOpen aria-hidden="true" />
                </button>
                <button type="button" aria-label="Search chats" onClick={() => setSearchOpen(open => !open)} className="icon-button">
                    <LuSearch aria-hidden="true" />
                </button>
                <button type="button" aria-label="Open lab picker" onClick={() => setCompact(false)} className="icon-button">
                    <LuFlaskConical aria-hidden="true" />
                </button>
                <ChatCreateButton api={api} userData={userData} localData={localData} compact />
            </div>}
            <div className={`user-card ${compact ? "user-card-compact" : ""}`}>
                {!compact && <div className="min-w-0">
                    <p className="user-card-label">Signed in as</p>
                    <p className="truncate text-xs text-[var(--color-text)]">{userData.email}</p>
                </div>}
                <button type="button" onClick={() => setSettingsOpen(true)} aria-label="Open settings" title="Settings" className="icon-button">
                    <LuSettings aria-hidden="true" />
                </button>
            </div>
            {settingsOpen && <SettingsPopup email={userData.email} userId={userData.userId} theme={theme} onThemeChange={onThemeChange} onClose={() => setSettingsOpen(false)} />}
        </aside>
    );
}
