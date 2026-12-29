/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,ts,jsx,tsx}'],
  theme: {
    extend: {
      fontFamily: {
        sans: ['"Plus Jakarta Sans"', 'Inter', 'system-ui', '-apple-system', 'sans-serif'],
        mono: ['"JetBrains Mono"', 'ui-monospace', 'SFMono-Regular', 'monospace'],
      },
      colors: {
        carbon: {
          950: '#070a10',
          900: '#0c111b',
          850: '#111827',
          800: '#161f30',
          700: '#1f2b42',
          600: '#2d3c59',
        },
        amber: {
          450: '#f59e0b',
        },
      },
    },
  },
  plugins: [],
};
