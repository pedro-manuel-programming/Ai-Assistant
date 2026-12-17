import { useEffect, useRef, useState } from "react";
import { LuChevronDown, LuFlaskConical, LuSettings, LuX } from "react-icons/lu";
import { LabPickerStore } from "../LabPickerStore.js";
import LabSettingsPopup from "../../../popups/lab_settings_popup/LabSettingsPopup.jsx";
import LabCreateButton from "../lab_create_button/LabCreateButton.jsx";

const displayLabName = (name) =>
  name ? name.charAt(0).toUpperCase() + name.slice(1) : "Select a lab";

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
    const closeOnOutsideClick = (event) => {
      if (!pickerRef.current?.contains(event.target)) {
        setMenuOpen(false);
      }
    };

    document.addEventListener("pointerdown", closeOnOutsideClick);
    return () =>
      document.removeEventListener("pointerdown", closeOnOutsideClick);
  }, []);

  useEffect(() => {
    let active = true;
    setLabs(userData.getLabs());
    setLoading(true);
    userData
      .loadLabs(api)
      .then((nextLabs) => {
        if (!active) return;
        localData.setCurrentUserId(userData.userId, userData.email);
        setLabs(nextLabs);
        const savedLab = nextLabs.find(
          (lab) => String(lab.id) === String(localData.currentUserLab?.id),
        );
        const currentLab = savedLab || nextLabs[0] || null;
        if (currentLab) {
          setSelectedLabId(String(currentLab.id));
          localData.setCurrentUserLab(currentLab);
        }
      })
      .catch((cause) => {
        if (active) setError(cause.message);
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [userId]);

  const selectLab = (lab) => {
    setSelectedLabId(String(lab.id));
    localData.setCurrentUserLab(lab);
    onSelect?.(lab);
    setMenuOpen(false);
  };

  const selectedLab = labs.find((lab) => String(lab.id) === selectedLabId);

  const saveLabSettings = (updatedLab) => {
    const lab = userData.updateLabSettings(updatedLab);
    setLabs(userData.getLabs());
    if (localData.currentUserLab?.id === lab.id) localData.setCurrentUserLab(lab);
  };

  return (
    <section ref={pickerRef} className="lab-picker relative grid gap-3">
      <button
        type="button"
        onClick={() => setMenuOpen((open) => !open)}
        className="menu-trigger group flex h-9 min-w-24 w-full max-w-full items-center justify-start gap-1 rounded-lg px-1 text-center text-xl font-bold tracking-[-.02em] text-[var(--color-text)] transition-all duration-200 hover:bg-[var(--color-surface-hover)] active:scale-[.98]"
      >
        <LuFlaskConical
          className="h-4 w-4 shrink-0 text-[var(--color-lab-icon)]"
          aria-hidden="true"
        />
        <span className="min-w-0 flex-1 truncate text-center">
          {loading
            ? "Loading labs..."
            : displayLabName(
                labs.find((lab) => String(lab.id) === selectedLabId)?.name,
              )}
        </span>
        <LuChevronDown
          className={`h-4 w-4 shrink-0 text-[var(--color-text-muted)] transition-transform duration-200 ${menuOpen ? "rotate-180" : ""}`}
          aria-hidden="true"
        />
      </button>

      {menuOpen && (
        <div
          className="lab-picker-overlay"
          onMouseDown={(event) => {
            if (event.target === event.currentTarget) setMenuOpen(false);
          }}
        >
          <div className="lab-picker-modal">
            <div className="lab-picker-modal-header">
              <div>
                <span className="left-block-kicker">Workspace</span>
                <h2>Choose a lab</h2>
              </div>
              <button
                type="button"
                aria-label="Close lab picker"
                onClick={() => setMenuOpen(false)}
                className="icon-button"
              >
                <LuX aria-hidden="true" />
              </button>
            </div>
            <div className="lab-picker-options">
              {labs.map((lab) => (
                <div className="lab-picker-option" key={lab.id}>
                  <button
                    type="button"
                    onClick={() => selectLab(lab)}
                    className="lab-picker-option-select"
                  >
                    <LuFlaskConical aria-hidden="true" />
                    <span>{displayLabName(lab.name)}</span>
                    <small>{String(lab.id) === selectedLabId ? "Current lab" : "Open lab"}</small>
                  </button>
                  <button
                    type="button"
                    aria-label={`Settings for ${lab.name}`}
                    onClick={(event) => {
                      event.stopPropagation();
                      setMenuOpen(false);
                      setSettingsLab(lab);
                    }}
                    className="lab-picker-option-settings"
                  >
                    <LuSettings aria-hidden="true" />
                  </button>
                </div>
              ))}
            </div>
            <div className="lab-picker-add">
              <LabCreateButton
                api={api}
                userData={userData}
                localData={localData}
                onCreated={(lab) => {
                  setLabs(userData.getLabs());
                  setSelectedLabId(String(lab.id));
                  localData.setCurrentUserLab(lab);
                  setMenuOpen(false);
                }}
              />
            </div>
          </div>
        </div>
      )}

      {error && <p className="text-sm text-[var(--color-danger)]">{error}</p>}
      {settingsLab && (
        <LabSettingsPopup
          api={api}
          userId={userId}
          email={userData.email}
          userData={userData}
          localData={localData}
          lab={settingsLab}
          onSave={saveLabSettings}
          onClose={() => setSettingsLab(null)}
        />
      )}
    </section>
  );
}
