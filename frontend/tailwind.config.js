/** @type {import('tailwindcss').Config} */
module.exports = {
  content: ["./src/**/*.{html,ts}"],
  darkMode: 'class',
  theme: {
    extend: {
      fontFamily: { sans: ['Inter', 'system-ui', 'sans-serif'] },
    },
  },
  // Preflight BẬT: cần bộ reset base của Tailwind (đặc biệt border-style: solid)
  // để native input/select/textarea/button không dùng viền bevel inset/outset của trình duyệt.
  // (Trước đây tắt để tránh xung đột Ng Zorro — nay đã gỡ Ng Zorro nên bật lại.)
  plugins: [],
};
