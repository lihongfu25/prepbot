/** @type {import('tailwindcss').Config} */
module.exports = {
  content: ["./src/**/*.{html,ts}"],
  darkMode: 'class',
  theme: {
    extend: {
      fontFamily: { sans: ['Inter', 'system-ui', 'sans-serif'] },
    },
  },
  // QUAN TRỌNG: tắt preflight để Tailwind không xung đột CSS với Ng Zorro (Ant Design)
  corePlugins: { preflight: false },
  plugins: [],
};
