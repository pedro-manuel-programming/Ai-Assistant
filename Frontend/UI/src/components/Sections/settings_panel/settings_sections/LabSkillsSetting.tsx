import { useEffect, useState } from "react";
import { BookOpen, Plus } from "lucide-react";
import { Button } from "@/components/ui/button";
import { useApp } from "@/logic/AppContext";
import SkillDialog from "./SkillDialog";

type Skill = { id?: number | string; name?: string; description?: string; content?: string };

export default function LabSkillsSetting({ labId }: { labId: number }) {
  const { labSettings } = useApp();
  const [skills, setSkills] = useState<Skill[]>([]);
  const [editing, setEditing] = useState<Skill | null>(null);
  const [dialogOpen, setDialogOpen] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    void labSettings.skills.findAll(labId)
      .then((items) => setSkills(items as Skill[]))
      .catch(() => setError("Unable to load skills."));
  }, [labId]);

  const remove = async (skill: Skill) => {
    if (skill.id === undefined) return;
    try {
      await labSettings.skills.delete(labId, skill.id);
      setSkills((current) => current.filter((item) => item.id !== skill.id));
    } catch {
      setError("Unable to delete skill.");
    }
  };

  return <>
    <div className="mb-6">
      <p className="mb-2 text-xs font-semibold uppercase tracking-[0.18em] text-[#6f5fa8]">Lab settings</p>
      <h1 className="text-2xl font-semibold text-[#4b3f72]">Skills</h1>
      <p className="mt-1 text-sm text-[#83786c]">Reusable instructions included when relevant to a question.</p>
    </div>
    {error && <p role="alert" className="mb-4 text-sm text-red-600">{error}</p>}
    <section className="space-y-4 rounded-2xl border border-[#e6dfd2] bg-[#fffdf8] p-5 shadow-sm">
      <div className="flex items-center justify-between gap-3">
        <h2 className="flex items-center gap-2 font-semibold text-[#4b3f72]"><BookOpen className="size-4" />Lab skills</h2>
        <Button type="button" onClick={() => { setEditing(null); setDialogOpen(true); }} className="size-9 rounded-xl bg-[#4b3f72] p-0 text-white hover:bg-[#3f345f]" aria-label="Add skill"><Plus className="size-4" /></Button>
      </div>
      {skills.length === 0 && <p className="text-sm text-[#83786c]">No skills yet.</p>}
      {skills.map((skill) => <div key={skill.id} className="flex items-start justify-between gap-3 rounded-xl border border-[#e6dfd2] bg-[#faf8f4] p-3">
        <div className="min-w-0"><p className="font-medium text-[#29252d]">{skill.name}</p><p className="mt-1 text-xs text-[#83786c]">{skill.description || "No description"}</p></div>
        <div className="flex shrink-0 gap-3 text-xs"><button type="button" className="text-[#6f5fa8]" onClick={() => { setEditing(skill); setDialogOpen(true); }}>Edit</button><button type="button" className="text-red-600" onClick={() => void remove(skill)}>Delete</button></div>
      </div>)}
    </section>
    <SkillDialog labId={labId} skill={editing} open={dialogOpen} onOpenChange={setDialogOpen}
      onSaved={(skill) => setSkills((current) => skill.id === undefined ? [...current, skill] : current.map((item) => item.id === skill.id ? skill : item))} />
  </>;
}
