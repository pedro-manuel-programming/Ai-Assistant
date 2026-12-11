import { useEffect, useRef, useState } from "react";
import { LuChevronDown, LuFlaskConical, LuSettings } from "react-icons/lu";
import { LabPickerStore } from "./LabPickerStore.js";
import LabSettingsPopup from "./LabSettingsPopup.jsx";

const displayLabName = name => name ? name.charAt(0).toUpperCase() + name.slice(1) : "Select a lab";

export default function LabPicker({ api, userData, localData, onSelect }) {
  const storeRef = useRef(new LabPickerStore(api));
  const pickerRef = useRef(null);
  const userId = localData.currentUserId;
  const [labs, setLabs] = useState(() => userData.getLabs());
  const [selectedLabId, setSelectedLabId] = useState("");
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const [menuOpen, setMenuOpen] = useState(false);
  const [settingsLab, setSettingsLab] = useState(null);

  useEffect(() => {
    const closeOnOutsideClick = event => {
      if (!pickerRef.current?.contains(event.target)) {
        setMenuOpen(false);
      }
    };

    document.addEventListener("pointerdown", closeOnOutsideClick);
    return () => document.removeEventListener("pointerdown", closeOnOutsideClick);
  }, []);

  useEffect(() => {
    let active = true;
    setLabs(userData.getLabs());
    setLoading(true);
    userData.loadLabs(api)
      .then(nextLabs => {
        if (!active) return;
        setLabs(nextLabs);
        const currentLab = localData.currentUserLab || nextLabs[0] || null;
        if (currentLab) {
          setSelectedLabId(String(currentLab.id));
          localData.setCurrentUserLab(currentLab);
        }
      })
      .catch(cause => {
        if (active) setError(cause.message);
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [userId]);

  const selectLab = lab => {
    setSelectedLabId(String(lab.id));
    localData.setCurrentUserLab(lab);
    onSelect?.(lab);
    setMenuOpen(false);
  };

  const selectedLab = labs.find(lab => String(lab.id) === selectedLabId);

  const saveLabSettings = updatedLab => {
    const lab = userData.replaceLab(updatedLab);
    setLabs(userData.getLabs());
    localData.setCurrentUserLab(lab);
    onSelect?.(lab);
  };

  return (
    <section ref={pickerRef} className="lab-picker relative grid gap-3">
      <button
        type="button"
        onClick={() => setMenuOpen(open => !open)}
          className="menu-trigger group flex h-9 min-w-24 w-full max-w-full items-center justify-start gap-1 rounded-lg px-1 text-center text-xl font-bold tracking-[-.02em] text-[var(--color-text)] transition-all duration-200 hover:bg-[var(--color-surface-hover)] active:scale-[.98]"
      >
        <LuFlaskConical className="h-4 w-4 shrink-0 text-[var(--color-lab-icon)]" aria-hidden="true" />
        <span className="min-w-0 flex-1 truncate text-center">{loading ? "Loading labs..." : displayLabName(labs.find(lab => String(lab.id) === selectedLabId)?.name)}</span>
        <LuChevronDown className={`h-4 w-4 shrink-0 text-[var(--color-text-muted)] transition-transform duration-200 ${menuOpen ? "rotate-180" : ""}`} aria-hidden="true" />
      </button>

      {menuOpen && <div className="animate-[menuIn_180ms_ease-out] absolute left-0 top-full z-10 mt-2 grid w-full gap-2 rounded-xl border border-[var(--color-border)] bg-[var(--color-surface)] p-3 shadow-xl">
        {labs.map(lab => (
          <div key={lab.id} className="group flex w-full items-center rounded-lg hover:bg-[var(--color-surface-hover)]">
          <button
            key={lab.id}
            type="button"
            onClick={() => selectLab(lab)}
            className="min-w-0 flex-1 truncate rounded-lg px-3 py-2 text-left text-[var(--color-text)]"
          >
            {displayLabName(lab.name)}
          </button>
          <button type="button" aria-label={`Settings for ${lab.name}`} onClick={event => { event.stopPropagation(); setSettingsLab(lab); }} className="mr-1 grid h-7 w-7 place-items-center rounded-lg text-[var(--color-text-muted)] transition-colors hover:bg-[var(--color-surface-elevated)] hover:text-[var(--color-text)]">
            <LuSettings className="h-3.5 w-3.5" aria-hidden="true" />
          </button>
          </div>
        ))}

      </div>}

      {error && <p className="text-sm text-[var(--color-danger)]">{error}</p>}
      {settingsLab && <LabSettingsPopup api={api} userId={userId} lab={settingsLab} onSave={saveLabSettings} onClose={() => setSettingsLab(null)} />}
    </section>
  );
}
