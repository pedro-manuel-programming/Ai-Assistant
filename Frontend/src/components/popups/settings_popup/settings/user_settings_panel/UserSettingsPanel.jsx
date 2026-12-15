import { LuUserRound } from "react-icons/lu";

export default function UserSettingsPanel({ email, userId }) {
  return (
    <div className="grid gap-5">
      <div>
        <div className="flex items-center gap-3">
          <LuUserRound
            className="h-8 w-8 text-[var(--color-accent)]"
            aria-hidden="true"
          />
          <h1 className="text-3xl font-semibold tracking-tight text-[var(--color-text)]">
            User Data
          </h1>
        </div>
        <p className="mt-2 text-sm text-[var(--color-text-muted)]">
          Manage your account information and identity.
        </p>
      </div>
      <div className="grid gap-3 rounded-xl border border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-3">
        <div>
          <p className="text-xs text-[var(--color-text-muted)]">Email</p>
          <p className="truncate text-sm text-[var(--color-text)]">{email}</p>
        </div>
        <div>
          <p className="text-xs text-[var(--color-text-muted)]">User ID</p>
          <p className="text-sm text-[var(--color-text)]">{userId}</p>
        </div>
      </div>
    </div>
  );
}
