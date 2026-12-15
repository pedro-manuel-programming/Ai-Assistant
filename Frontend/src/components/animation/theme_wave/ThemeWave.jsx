export default function ThemeWave({ theme, onDone }) {
  return (
    <div
      className="theme-wave"
      style={{ backgroundColor: theme === "dark" ? "#212121" : "#ffffff" }}
      onAnimationEnd={onDone}
      aria-hidden="true"
    />
  );
}
