# GroundTruth AI — Accessibility Audit

**Scope:** React + Vite Web Application (`AppLayout.jsx`, `Navbar.jsx`, `Sidebar.jsx`, Forms, Maps, Dashboards).

---

## 1. Verified Accessibility Controls

| Category | Implementation Status | Verified Elements |
| :--- | :--- | :--- |
| **Skip Navigation & Landmarks** | **Implemented & Tested** | `AppLayout.jsx` renders an accessible `<a href="#main-content">Skip to main content</a>` skip link verified by automated Vitest assertion; structured `<header>`, `<aside>`, `<nav>`, `<main>` regions. |
| **Keyboard & Focus Indicators** | **Implemented** | Visible focus rings on inputs/buttons via Tailwind focus utilities; interactive map pin placement paired with explicit coordinate/search controls; accessible modal confirmation dialogs (`ConfirmationDialog.jsx`). |
| **Form Validation & Announcements** | **Implemented** | Form validation errors use `role="alert"` and `aria-live="assertive"` (`ReportIssuePage.jsx`); explicit labels/aria-labels on language selector, city selector, filters, and consent checkboxes (`RegisterPage.jsx`). |
| **Color Contrast & Reduced Motion** | **Implemented** | Dark navy (`#080D19` / `#101827`) background paired with high-contrast slate/white text (`#F8FAFC`) and cyan/teal highlights; avoids flashy blocking animations and respects browser reduced-motion defaults. |
| **Responsive Layouts & Screen Readers** | **Implemented** | Responsive grid layouts (`grid-cols-1`, `sm:`, `lg:`) across mobile, tablet, and desktop; mobile sidebar drawer toggle carries `aria-label="Toggle navigation"`. |

---

## 2. Remaining Accessibility Follow-Ups

1. **Automated Lighthouse / axe-core Run Against Live Hosting:** Run headless Lighthouse + axe-core checks against live static frontend host deployment across `/` (Landing), `/cities`, `/nearby`, `/citizen/report`, and `/admin/dashboard` on desktop and mobile viewports.
2. **Chart Screen-Reader Summaries:** Recharts `<ResponsiveContainer>` visualizations benefit from an adjacent text summary or data table (already partially accompanied by KPI cards; add `aria-label` descriptions on chart containers where helpful).
3. **Interactive Map Keyboard Parity:** Ensure Leaflet keyboard panning/zooming instructions and text-based list view toggle (`/nearby` list mode) remain prominently visible for keyboard-only users.
