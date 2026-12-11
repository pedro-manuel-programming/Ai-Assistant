import { useEffect, useState } from "react";
import { LuSettings, LuX } from "react-icons/lu";

export default function LabSettingsPopup({ api, userId, lab, onSave, onClose }) {
  const [description, setDescription] = useState(lab.description || "");
  const [documentsUrlUploader, setDocumentsUrlUploader] = useState(lab.documentsUrlUploader || "");
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    const closeOnEscape = event => event.key === "Escape" && onClose();
    document.addEventListener("keydown", closeOnEscape);
    return () => document.removeEventListener("keydown", closeOnEscape);
  }, [onClose]);

  const save = async event => {
    event.preventDefault();
    setSaving(true);
    setError("");
    try {
      const updated = await api.profileSettings.update(userId, lab.id, {
        name: lab.name,
        description: description.trim() || null,
        documents_url_uploader: documentsUrlUploader.trim() || null
      });
      onSave(updated);
      onClose();
    } catch (cause) {
      setError(cause.message);
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-[var(--color-overlay)] p-4" onMouseDown={event => event.target === event.currentTarget && onClose()}>
      <form onSubmit={save} className="wave-popup grid w-full max-w-md gap-4 rounded-2xl border border-[var(--color-border)] bg-[var(--color-surface)] p-5 shadow-2xl" onMouseDown={event => event.stopPropagation()}>
        <header className="flex items-center justify-between">
          <div className="flex items-center gap-2"><LuSettings className="h-5 w-5 text-[var(--color-accent)]" aria-hidden="true" /><h2 className="text-lg font-semibold text-[var(--color-text)]">Lab settings</h2></div>
          <button type="button" onClick={onClose} aria-label="Close lab settings" className="grid h-8 w-8 place-items-center rounded-lg text-[var(--color-text-muted)] hover:bg-[var(--color-surface-hover)] hover:text-[var(--color-text)]"><LuX className="h-4 w-4" /></button>
        </header>
        <p className="text-sm text-[var(--color-text-muted)]">{lab.name}</p>
        <textarea value={description} onChange={event => setDescription(event.target.value)} placeholder="Description" rows={3} className="resize-none rounded-lg border border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-2 text-sm text-[var(--color-text)] outline-none focus:border-[var(--color-accent)]" />
        <input value={documentsUrlUploader} onChange={event => setDocumentsUrlUploader(event.target.value)} placeholder="Document uploader URL" type="url" className="rounded-lg border border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-2 text-sm text-[var(--color-text)] outline-none focus:border-[var(--color-accent)]" />
        {error && <p className="text-sm text-[var(--color-danger)]">{error}</p>}
        <button type="submit" disabled={saving} className="rounded-lg bg-[var(--color-accent)] px-3 py-2 text-sm text-[var(--color-on-accent)] disabled:opacity-50">{saving ? "Saving..." : "Save changes"}</button>
      </form>
    </div>
  );
}
