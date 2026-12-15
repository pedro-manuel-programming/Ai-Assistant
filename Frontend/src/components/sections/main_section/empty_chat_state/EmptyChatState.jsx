import { LuCode, LuMail, LuPalette } from "react-icons/lu";

export default function EmptyChatState() {
  return (
    <div className="empty-chat-state">
      <h1>What&apos;s on the agenda today?</h1>
      <div className="empty-chat-suggestions">
        <p>
          <LuMail
            className="suggestion-icon suggestion-icon-mail"
            aria-hidden="true"
          />{" "}
          Summarize my college emails weekly, highlighting deadlines, schedule
          changes, and required...
        </p>
        <p>
          <LuCode
            className="suggestion-icon suggestion-icon-code"
            aria-hidden="true"
          />{" "}
          Help me design and build a clean programming project, explaining each
          step and tradeoff...
        </p>
        <p>
          <LuPalette
            className="suggestion-icon suggestion-icon-art"
            aria-hidden="true"
          />{" "}
          Create a visual concept for a 3D scene with image references,
          lighting, and artistic direction...
        </p>
      </div>
    </div>
  );
}
