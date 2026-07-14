# Design Specification - Aura Books (Android Story Reader)

This document outlines the visual design, typography, spacing, and component architecture for the Aura Books application.

## 1. Color Palette

The app follows a **Material 3** color system with a custom **Reader-Centric Palette** designed to reduce eye strain.

| Role | Hex Code | Description |
| :--- | :--- | :--- |
| **Primary** | `#0a4357` | Teal. Key actions, progress indicators, active states. |
| **Secondary** | `#735c00` | Gold. Reserved for VIP status, premium badges, "Unlock" CTAs. |
| **Tertiary** | `#263688` | Indigo. Category tags and secondary interactive elements. |
| **Background** | `#faf9f6` | Antique Paper. Minimizes blue light glare. |
| **Surface** | `#faf9f6` | Main background for cards and elevated components. |
| **On-Surface** | `#1a1c1a` | High-contrast text. |
| **On-Surface-Variant** | `#41484c` | Medium-contrast text for metadata and descriptions. |
| **Outline-Variant** | `#c0c7cc` | Low-opacity borders and dividers. |
| **Error** | `#ba1a1a` | Alerts and destructive actions. |

## 2. Typography

A **Dual-Typeface Engine** is used to balance modern UI with high-quality long-form reading.

| Level | Font Family | Size / Line Height | Usage |
| :--- | :--- | :--- | :--- |
| **Display LG** | Plus Jakarta Sans | 57px / 64px | Hero headlines |
| **Headline LG** | Plus Jakarta Sans | 32px / 40px | Screen titles |
| **Title MD** | Plus Jakarta Sans | 16px / 24px | Section headers, card titles |
| **Body Reading** | Literata | 18px / 32px | Long-form novel text (Serif) |
| **Label SM** | Inter | 11px / 16px | Metadata, timestamps, dense utility text |

## 3. Spacing & Layout

The system uses a **Material 3 8dp Grid**.

- **Gutter / Container Padding:** 16dp
- **Stack Gap:** 12dp (Between items in a list or carousel)
- **Section Margin:** 32dp (Between major sections like "Recently Updated" and "Trending")
- **Baseline:** 4dp (Typographic alignment)
- **Max Width (Tablet):** Capped at 720dp for reading comfort.

## 4. Components

### Cards
- **Book Covers:** 2:3 vertical aspect ratio. 16dp (`rounded-lg`) corner radius.
- **Surface Cards:** 12dp corner radius with 1dp `outline-variant` stroke.

### Buttons & Inputs
- **Primary Buttons:** 12px radius. Height: 48dp or 56dp.
- **Search Bar:** Tonal elevation Level 1 with 20px backdrop blur when scrolling.

### Navigation
- **Bottom Navigation:** Pill-shaped indicator for active state (Teal).
- **Top App Bar:** Semi-opaque with backdrop blur on scroll.

---

## 5. Screen Layouts & Implementations

### 1. Splash Screen
- **Description:** Entry screen showing branding.
- **Android File:** `com.example.truyenhay.ui.splash.SplashActivity` / `activity_splash.xml`

### 2. Login & Register
- **Description:** User authentication flow.
- **Android Files:** 
  - `com.example.truyenhay.ui.auth.LoginActivity` / `activity_login.xml`
  - `com.example.truyenhay.ui.auth.RegisterActivity` / `activity_register.xml`

### 3. Trang Chủ (Home)
- **Description:** Landing page with featured carousel, category chips, and story lists.
- **Layout:** `NestedScrollView` containing a `ViewPager2` (Banner), `RecyclerView` (Genres), and multiple `RecyclerViews` for story sections.
- **Stitch ID:** `projects/5291820867834058751/screens/3d0f53ea0b1649b5997fb083b0499ee7`
- **Android File:** `com.example.truyenhay.ui.home.HomeFragment` / `fragment_home.xml`

### 4. Tìm Kiếm & Khám Phá (Search & Discover)
- **Description:** Interactive search with trending keywords and genre browsing.
- **Layout:** `SearchView` in top bar. `FlexboxLayout` or `RecyclerView` with Chips for trending.
- **Stitch ID:** `projects/5291820867834058751/screens/5be92e9b08f6452892e0ff2968a6ce38`
- **Android File:** `com.example.truyenhay.ui.search.SearchFragment` / `fragment_search.xml`

### 5. Chi Tiết Truyện (Story Detail)
- **Description:** Full story info, synopsis, and chapter navigation.
- **Layout:** `CollapsingToolbarLayout` for the header image. `TabLayout` for Summary/Chapters.
- **Stitch ID:** `projects/5291820867834058751/screens/cc152aca959b409aa29dd4f2d09468d2`
- **Android File:** `com.example.truyenhay.ui.detail.BookDetailActivity` / `activity_book_detail.xml`

### 6. Trình Đọc Truyện (Story Reader)
- **Description:** The core reading experience (Manga vertical scroll or Novel text).
- **Layout:** `RecyclerView` for images (Comic) or a custom `TextView` with settings (Novel).
- **Stitch ID:** `projects/5291820867834058751/screens/ac54e95de9ab42ea95be91ef04bdb935`
- **Android File:** `com.example.truyenhay.ui.reader.ReaderActivity` / `activity_reader.xml`

### 7. Tủ Sách Cá Nhân (Personal Library / Bookshelf)
- **Description:** User's followed stories.
- **Layout:** `TabLayout` with `ViewPager2` showing lists of stories.
- **Stitch ID:** `projects/5291820867834058751/screens/45619e19c321455b972308c7e1ea6511`
- **Android File:** `com.example.truyenhay.ui.bookshelf.BookshelfFragment` / `fragment_bookshelf.xml`

### 8. Reading History
- **Description:** User's reading history.
- **Android File:** `com.example.truyenhay.ui.history.HistoryFragment` / `fragment_history.xml`

### 9. Danh sách truyện theo thể loại (Genre List)
- **Description:** Grid of stories filtered by a specific category.
- **Layout:** `RecyclerView` with `GridLayoutManager` (3 columns).
- **Stitch ID:** `projects/5291820867834058751/screens/d1ad0f93b26947acad80279f802d7ca1`
- **Android File:** `com.example.truyenhay.ui.genre.GenreActivity` / `activity_genre.xml`

### 10. Hồ Sơ & VIP (Profile & VIP)
- **Description:** Account settings, bio, and subscription details.
- **Layout:** Vertical `LinearLayout` with stylized VIP Card (Gold gradient).
- **Stitch ID:** `projects/5291820867834058751/screens/ec74c39e6b1540e9b1bcf032fbc387a8`
- **Android File:** `com.example.truyenhay.ui.profile.ProfileFragment` / `fragment_profile.xml`

### 11. Settings Screen
- **Description:** App-wide settings.
- **Android File:** `com.example.truyenhay.ui.settings.SettingsActivity` / `activity_settings.xml`

---

## Android Kotlin XML Notes
- Use **ViewBinding** for all Activities and Fragments.
- Implement **Glide** for image loading with placeholder/error states.
- Follow **Material 3** naming conventions in `themes.xml` and `colors.xml`.
- Use **Navigation Component** for fragment transactions and back-stack management.
