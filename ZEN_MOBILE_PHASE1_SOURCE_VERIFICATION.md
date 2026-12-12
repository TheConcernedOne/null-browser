# ZEN MOBILE — Phase 1 Source Verification Report

**Date**: 2026-12-08  
**Project**: Zen Browser Android (`D:\Zen-android`)  
**Scope**: READ-ONLY source-level verification — no modifications applied

---

## 1. MainViewModel.kt — Source-Level Error Confirmed

### 1.1 Locations of Incorrect Qualified Names

| Method | Line | Current (Incorrect) | Actual Declaration |
|--------|------|---------------------|-------------------|
| `setSplitViewLayout()` | 419 | `SplitViewState.SplitLayout` | `app.zen.browser.model.SplitLayout` (top-level enum) |
| `updateSplitViewPanes()` | 426 | `SplitViewState.SplitPane` | `app.zen.browser.model.SplitPane` (top-level data class) |

### 1.2 Actual Declarations in `Tab.kt`

**File**: `D:\Zen-android\app\src\main\java\app\zen\browser\model\Tab.kt`  
**Package**: `app.zen.browser.model`

```kotlin
// Line 65: SplitViewState (data class)
data class SplitViewState(
    val layout: SplitLayout = SplitLayout.HORIZONTAL,  // References top-level SplitLayout
    val panes: List<SplitPane> = emptyList(),         // References top-level SplitPane
    val activePaneIndex: Int = 0,
)

// Line 72-74: SplitLayout (TOP-LEVEL enum class)
enum class SplitLayout {
    HORIZONTAL, VERTICAL, GRID_2X2, GRID_3X1
}

// Line 77-81: SplitPane (TOP-LEVEL data class)
data class SplitPane(
    val id: String = java.util.UUID.randomUUID().toString(),
    val tabId: String? = null,
    val weight: Float = 1.0f,
)
```

### 1.3 Current Imports in MainViewModel.kt (Lines 11-14)

```kotlin
import app.zen.browser.model.SplitViewState
import app.zen.browser.model.Tab
import app.zen.browser.model.TabFolder
import app.zen.browser.model.Workspace
```

**Missing imports**: `SplitLayout` and `SplitPane` (both in same package `app.zen.browser.model`)

### 1.4 Generated Stub Evidence (`MainViewModel.java`)

| Location | Generated Code | Issue |
|----------|----------------|-------|
| Line 3 | `@error.NonExistentClass()` | Class-level poison annotation |
| Line 230 | `error.NonExistentClass layout` | Parameter type unresolved |
| Line 234 | `java.util.List<error.NonExistentClass> panes` | Parameter type unresolved |

---

## 2. Three StateFlow-Using ViewModels — Imports Correct

### 2.1 ExtensionStoreViewModel.kt
**File**: `D:\Zen-android\app\src\main\java\app\zen\browser\ui\settings\ExtensionStoreViewModel.kt`

| Line | Import | Usage |
|------|--------|-------|
| 7 | `import kotlinx.coroutines.flow.MutableStateFlow` | Line 34: `private val _uiState = MutableStateFlow(UiState())` |
| 8 | `import kotlinx.coroutines.flow.asStateFlow` | Line 35: `val uiState = _uiState.asStateFlow()` |

**Generated Stub** (`ExtensionStoreViewModel.java`):
- Line 3: `@error.NonExistentClass()` — **class-level only**
- Lines 9-11: `kotlinx.coroutines.flow.MutableStateFlow<UiState> _uiState` ✅ **RESOLVED**
- Line 11: `kotlinx.coroutines.flow.StateFlow<UiState> uiState` ✅ **RESOLVED**

### 2.2 ImportProfileViewModel.kt
**File**: `D:\Zen-android\app\src\main\java\app\zen\browser\ui\settings\ImportProfileViewModel.kt`

| Line | Import | Usage |
|------|--------|-------|
| 7 | `import kotlinx.coroutines.flow.MutableStateFlow` | Line 37: `private val _uiState = MutableStateFlow(UiState())` |
| 8 | `import kotlinx.coroutines.flow.asStateFlow` | Line 38: `val uiState = _uiState.asStateFlow()` |

**Generated Stub** (`ImportProfileViewModel.java`):
- Line 3: `@error.NonExistentClass()` — **class-level only**
- Lines 9-11: `kotlinx.coroutines.flow.MutableStateFlow<UiState> _uiState` ✅ **RESOLVED**
- Line 11: `kotlinx.coroutines.flow.StateFlow<UiState> uiState` ✅ **RESOLVED**

### 2.3 ModMarketplaceViewModel.kt
**File**: `D:\Zen-android\app\src\main\java\app\zen\browser\ui\settings\ModMarketplaceViewModel.kt`

| Line | Import | Usage |
|------|--------|-------|
| 6 | `import kotlinx.coroutines.flow.MutableStateFlow` | Line 32: `private val _uiState = MutableStateFlow(UiState())` |
| 7 | `import kotlinx.coroutines.flow.asStateFlow` | Line 33: `val uiState = _uiState.asStateFlow()` |

**Generated Stub** (`ModMarketplaceViewModel.java`):
- Line 3: `@error.NonExistentClass()` — **class-level only**
- Lines 9-11: `kotlinx.coroutines.flow.MutableStateFlow<UiState> _uiState` ✅ **RESOLVED**
- Line 11: `kotlinx.coroutines.flow.StateFlow<UiState> uiState` ✅ **RESOLVED**

---

## 3. SettingsViewModel.kt — No Direct StateFlow/DataStore Usage

**File**: `D:\Zen-android\app\src\main\java\app\zen\browser\ui\settings\SettingsViewModel.kt`

| Imports | Lines |
|---------|-------|
| `androidx.lifecycle.LiveData` | 5 |
| `app.zen.browser.prefs.PreferencesRepository` | 7 |

**No imports of**: `kotlinx.coroutines.flow.*`, `androidx.datastore.*`, `androidx.lifecycle.MutableStateFlow`

**Generated Stub** (`SettingsViewModel.java`):
- Line 3: `@error.NonExistentClass()` — **class-level only**
- All fields are `androidx.lifecycle.LiveData<...>` or `PreferencesRepository` (interface) ✅ **ALL RESOLVED**

---

## 4. Search Results — No Incorrect Imports Found

### 4.1 StateFlow Import Search
```bash
grep -r "androidx\.lifecycle\.MutableStateFlow" app/src --include="*.kt"
# Result: NO MATCHES
```

```bash
grep -r "kotlinx\.coroutines\.flow\.(MutableStateFlow|StateFlow)" app/src --include="*.kt"
# Result: 3 matches — all correct imports from kotlinx.coroutines.flow
```

### 4.2 DataStore Import Search
```bash
grep -r "androidx\.datastore" app/src --include="*.kt"
# Result: NO MATCHES in Kotlin sources
```

**DataStore usage is isolated in Java wrapper** (`DataStoreWrapperImpl.java`) — not processed by KAPT stub generation.

---

## 5. NonExistentClass Inventory — All Five Affected Files

| File | Stub Class-Level | Stub Field/Param NonExistentClass | Source Cause |
|------|------------------|-----------------------------------|--------------|
| `MainViewModel.java` | Line 3 ✅ | Lines 230, 234 (params) | **Source error**: wrong qualified names `SplitViewState.SplitLayout/SplitPane` |
| `ExtensionStoreViewModel.java` | Line 3 ✅ | None | **Classpath issue**: KAPT compiler classpath missing implementation artifacts |
| `ImportProfileViewModel.java` | Line 3 ✅ | None | **Classpath issue**: same as above |
| `ModMarketplaceViewModel.java` | Line 3 ✅ | None | **Classpath issue**: same as above |
| `SettingsViewModel.java` | Line 3 ✅ | None | **Classpath issue**: same as above |

### Key Distinction

| Category | Files | Resolution |
|----------|-------|------------|
| **Source-level error** | MainViewModel | Fix imports + qualified names in source |
| **KAPT classpath issue** | ExtensionStoreViewModel, ImportProfileViewModel, ModMarketplaceViewModel, SettingsViewModel | Requires Option E (runtime classpath → KAPT libraries) |

---

## 6. Minimal Proposed Diff — MainViewModel.kt Only

### File: `D:\Zen-android\app\src\main\java\app\zen\browser\ui\main\MainViewModel.kt`

```diff
--- a/app/src/main/java/app/zen/browser/ui/main/MainViewModel.kt
+++ b/app/src/main/java/app/zen/browser/ui/main/MainViewModel.kt
@@ -11,6 +11,8 @@ import app.zen.browser.gecko.ZenGeckoSession
  import app.zen.browser.model.SplitViewState
  import app.zen.browser.model.Tab
  import app.zen.browser.model.TabFolder
  import app.zen.browser.model.Workspace
+ import app.zen.browser.model.SplitLayout
+ import app.zen.browser.model.SplitPane
  import app.zen.browser.prefs.PreferencesRepository
  import dagger.hilt.android.HiltViewModel
  import javax.inject.Inject
@@ -416,8 +418,8 @@ class MainViewModel @Inject constructor(
 
     fun setSplitViewLayout(layout: SplitViewState.SplitLayout) {
-        val current = _splitViewState.value ?: SplitViewState()
+    fun setSplitViewLayout(layout: SplitLayout) {
+        val current = _splitViewState.value ?: SplitViewState()
         val updated = current.copy(layout = layout)
         _splitViewState.postValue(updated)
         saveSplitViewState(updated)
@@ -425,8 +427,8 @@ class MainViewModel @Inject constructor(
 
     fun updateSplitViewPanes(panes: List<SplitViewState.SplitPane>) {
-        val current = _splitViewState.value ?: SplitViewState()
+    fun updateSplitViewPanes(panes: List<SplitPane>) {
+        val current = _splitViewState.value ?: SplitViewState()
         val updated = current.copy(panes = panes)
         _splitViewState.postValue(updated)
         saveSplitViewState(updated)
```

**Scope**: 2 added imports + 2 signature corrections  
**Impact**: Removes `error.NonExistentClass` from MainViewModel stub parameter types

---

## 7. Verification: Is MainViewModel Correction Sufficient?

### After Applying Only the MainViewModel.kt Fix:

| Generated Stub Element | Before Fix | After Fix (Predicted) |
|------------------------|------------|----------------------|
| Class-level `@error.NonExistentClass()` | Present | **Still present** (due to classpath issue) |
| `setSplitViewLayout` param type | `error.NonExistentClass` | `app.zen.browser.model.SplitLayout` ✅ |
| `updateSplitViewPanes` param type | `List<error.NonExistentClass>` | `List<app.zen.browser.model.SplitPane>` ✅ |

### Conclusion
- **MainViewModel parameter types**: **YES** — correction removes the two source-level `NonExistentClass` occurrences in method signatures
- **MainViewModel class-level annotation**: **NO** — `@error.NonExistentClass()` on class will persist due to KAPT classpath issue (missing implementation artifacts for other types in class hierarchy)
- **Other four ViewModels**: Unaffected — require Option E classpath fix

---

## 8. Files Requiring Changes (Phase 1 Scope Only)

| File | Change Type | Lines |
|------|-------------|-------|
| `app/src/main/java/app/zen/browser/ui/main/MainViewModel.kt` | Add 2 imports, fix 2 signatures | +2 imports, 2 signature changes |

**No other source files need modification for Phase 1.**

---

## 9. Next Steps (Phase 2+)

1. **Apply MainViewModel.kt fix** (this report's scope)
2. **Re-run KAPT stub generation** — verify MainViewModel param types resolve
3. **Apply Option E** (build script change) — add runtime classpath to KAPT libraries
4. **Re-run KAPT** — verify all five class-level `@error.NonExistentClass()` annotations removed
5. **Full compilation** — verify Room/Hilt annotation processors succeed

---

**Report Status**: Phase 1 complete — source-level errors verified and minimal diff prepared.  
**Authorization Required**: Apply MainViewModel.kt fix before proceeding to Phase 2.