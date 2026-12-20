import { useEffect, useState } from "react";

export default function SkillsPanel({ api, userId, profileSettingsId }) {
  const [skills, setSkills] = useState([]);
  const [editing, setEditing] = useState(null);
  const [form, setForm] = useState({ name: "", description: "", content: "" });
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);

  const load = async () => {
    setLoading(true);
    try {
      setSkills(await api.skills.findAll(userId, profileSettingsId));
      setError("");
    } catch (cause) { setError(cause.message); }
    finally { setLoading(false); }
  };

  useEffect(() => { void load(); }, [api, userId, profileSettingsId]);

  const reset = () => {
    setEditing(null);
    setForm({ name: "", description: "", content: "" });
  };

  const save = async (event) => {
    event.preventDefault();
    try {
      if (editing) {
        const ownerId = editing.profileSettingsId || profileSettingsId;
        const updated = await api.skills.update(userId, ownerId, editing.id, form);
        setSkills(current => current.map(skill => skill.id === updated.id ? updated : skill));
      } else {
        const created = await api.skills.create(userId, profileSettingsId, form);
        setSkills(current => [...current, created]);
      }
      reset();
      setError("");
    } catch (cause) { setError(cause.message); }
  };

  const edit = skill => {
    setEditing(skill);
    setForm({ name: skill.name || "", description: skill.description || "", content: skill.content || "" });
  };

  const remove = async skill => {
    try {
      await api.skills.delete(userId, skill.profileSettingsId || profileSettingsId, skill.id);
      setSkills(current => current.filter(item => item.id !== skill.id));
      if (editing?.id === skill.id) reset();
    } catch (cause) { setError(cause.message); }
  };

  return (
    <div className="grid gap-5">
      <div>
        <p className="text-xs font-semibold uppercase tracking-wider text-[var(--color-accent)]">Profile skills</p>
        <h2 className="mt-1 text-2xl font-semibold text-[var(--color-text)]">Skills</h2>
        <p className="mt-2 text-sm text-[var(--color-text-muted)]">Reusable instructions included when relevant to a question. The default profile shows all user skills.</p>
      </div>
      {error && <p className="text-sm text-[var(--color-danger)]">{error}</p>}
      <div className="grid gap-2">
        {loading ? <p className="empty-state">Loading skills...</p> : skills.length === 0 ? <p className="empty-state">No skills configured.</p> : skills.map(skill => (
          <div key={skill.id} className="flex items-start justify-between gap-3 rounded-xl border border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-3">
            <div className="min-w-0"><p className="font-medium text-[var(--color-text)]">{skill.name}</p><p className="text-xs text-[var(--color-text-muted)]">{skill.description || "No description"}{skill.profileName ? ` · ${skill.profileName}` : ""}</p></div>
            <div className="flex shrink-0 gap-2"><button type="button" onClick={() => edit(skill)} className="text-xs text-[var(--color-accent)]">Edit</button><button type="button" onClick={() => void remove(skill)} className="text-xs text-[var(--color-danger)]">Delete</button></div>
          </div>
        ))}
      </div>
      <form onSubmit={save} className="grid gap-3 rounded-xl border border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-4">
        <h3 className="font-medium text-[var(--color-text)]">{editing ? "Edit skill" : "New skill"}</h3>
        <input required value={form.name} onChange={event => setForm({ ...form, name: event.target.value })} placeholder="Skill name" className="rounded-lg border border-[var(--color-border)] bg-[var(--color-surface)] p-2 text-sm text-[var(--color-text)]" />
        <input value={form.description} onChange={event => setForm({ ...form, description: event.target.value })} placeholder="Short description" className="rounded-lg border border-[var(--color-border)] bg-[var(--color-surface)] p-2 text-sm text-[var(--color-text)]" />
        <textarea required value={form.content} onChange={event => setForm({ ...form, content: event.target.value })} placeholder="Instructions" rows={8} className="rounded-lg border border-[var(--color-border)] bg-[var(--color-surface)] p-2 text-sm text-[var(--color-text)]" />
        <div className="flex justify-end gap-2">{editing && <button type="button" onClick={reset} className="rounded-lg px-3 py-2 text-sm text-[var(--color-text-muted)]">Cancel</button>}<button type="submit" className="rounded-lg bg-[var(--color-accent)] px-4 py-2 text-sm text-white">{editing ? "Save skill" : "Create skill"}</button></div>
      </form>
    </div>
  );
}
