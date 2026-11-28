/** @type {import('tailwindcss').Config} */
module.exports = {
    darkMode: "class",
    content: ["./www/**/*.html", "./www/**/*.js"],
    theme: {
        extend: {
            fontFamily: {
                sans: ["Inter", "sans-serif"]
            },
            colors: {
                obsidian: "#0B0B0F",
                surface: "#13131A",
                card: "#181822",
                cardhover: "#21212E",
                brand: {
                    DEFAULT: "#FF5500",
                    light: "#FF6B00",
                    glow: "rgba(255, 85, 0, 0.35)"
                }
            }
        }
    }
};
