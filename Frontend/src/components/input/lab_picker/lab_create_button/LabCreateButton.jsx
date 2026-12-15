import { useRef, useState } from "react";
import { LuPlus, LuX } from "react-icons/lu";
import { LabPickerStore } from "../LabPickerStore.js";

export default function LabCreateButton({ api, userData, localData, onCreated }) {
  const storeRef = useRef(new LabPickerStore(api));
  const [open, setOpen] = useState(false);
  const [name, setName] = useState("");
  const [description, setDescription] = useState("");
  const [documentsUrlUploader, setDocumentsUrlUploader] = useState("");
  const [documentsUrlDownloader, setDocumentsUrlDownloader] = useState("");
  const [error, setError] = useState("");

  const createLab = async (event) => {
    event.preventDefault();
    if (!name.trim()) return;
    setError("");
    try {
      const lab = await storeRef.current.createLab(localData.currentUserId, {
        name: name.trim(),
        description: description.trim() || null,
        documents_url_uploader: documentsUrlUploader.trim() || null,
        documents_url_downloader: documentsUrlDownloader.trim() || null,
      });
      userData.addLab(lab);
      localData.setCurrentUserLab(lab);
      onCreated?.(lab);
      setName("");
      setDescription("");
      setDocumentsUrlUploader("");
      setDocumentsUrlDownloader("");
      setOpen(false);
    } catch (cause) {
      setError(cause.message);
    }
  };

  return (
    <>
      <button
        type="button"
        onClick={() => setOpen(true)}
        className="flex h-9 w-full items-center justify-start gap-2 rounded-lg px-2 text-left text-sm font-medium text-[var(--color-text-muted)] transition-all duration-200 hover:bg-[var(--color-surface-hover)] hover:text-[var(--color-accent)] active:scale-[.98]"
      >
        <LuPlus className="h-4 w-4 shrink-0" aria-hidden="true" />
        Add new lab
      </button>
      {open && (
        <div
          className="fixed inset-0 z-[70] flex items-center justify-center bg-[var(--color-overlay)] p-4"
          onMouseDown={(event) =>
            event.target === event.currentTarget && setOpen(false)
          }
        >
          <form
            onSubmit={createLab}
            className="wave-popup grid w-full max-w-md gap-4 rounded-2xl border border-[var(--color-border)] bg-[var(--color-surface)] p-5 shadow-2xl"
            onMouseDown={(event) => event.stopPropagation()}
          >
            <header className="flex items-center justify-between">
              <h2 className="text-lg font-semibold text-[var(--color-text)]">
                Add new lab
              </h2>
              <button
                type="button"
                onClick={() => setOpen(false)}
                className="grid h-8 w-8 place-items-center rounded-lg text-[var(--color-text-muted)] hover:bg-[var(--color-surface-hover)]"
              >
                <LuX className="h-4 w-4" />
              </button>
            </header>
            <input
              autoFocus
              value={name}
              onChange={(event) => setName(event.target.value)}
              placeholder="Lab name"
              className="rounded-lg border border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-2 text-sm text-[var(--color-text)]"
            />
            <textarea
              value={description}
              onChange={(event) => setDescription(event.target.value)}
              placeholder="Description"
              rows={3}
              className="resize-none rounded-lg border border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-2 text-sm text-[var(--color-text)]"
            />
            <input
              value={documentsUrlUploader}
              onChange={(event) => setDocumentsUrlUploader(event.target.value)}
              placeholder="Document uploader URL"
              type="url"
              className="rounded-lg border border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-2 text-sm text-[var(--color-text)]"
            />
            <input
              value={documentsUrlDownloader}
              onChange={(event) => setDocumentsUrlDownloader(event.target.value)}
              placeholder="Document downloader URL (optional)"
              type="url"
              className="rounded-lg border border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-2 text-sm text-[var(--color-text)]"
            />
            <p className="text-xs text-[var(--color-text-muted)]">
              Leave both blank to use this backend's local file storage.
            </p>
            {error && (
              <p className="text-sm text-[var(--color-danger)]">{error}</p>
            )}
            <button
              type="submit"
              className="rounded-lg bg-[var(--color-accent)] px-3 py-2 text-sm text-[var(--color-on-accent)]"
            >
              Create lab
            </button>
          </form>
        </div>
      )}
    </>
  );
}
