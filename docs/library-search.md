# Library search

The magnifier in the top bar opens a text field above the library. The field
filters what the library shows; it never changes the machines themselves.

## What a query matches

`LibrarySearch.matches` joins the machine's labels into one lowercase text and
requires **every whitespace-separated word** of the query to appear somewhere in
it:

| Label | Example |
| --- | --- |
| Name | `Xiaomi MI 2` |
| Android version / API / build id (`displayVersion`) | `Android 4.4.4 (API 19) (Build KOT49H)` |
| Skin / ROM identity | `MIUI 5` |
| Brand | `Xiaomi` |
| Model | `MI 2` |

So `miui 4.4` finds only the MIUI 4.4 machines, `api 19` finds everything on
KitKat, and `xiaomi kot49h` narrows to one firmware. Matching is
case-insensitive; extra spaces, tabs and newlines are ignored. A blank query
matches everything.

## What happens to the list

- The classic list, the grid and the 3D carousel all use the same filter.
- Filtering is a single pass over the rows: each machine is matched exactly once per keystroke
  (`filterRows` keeps a `BooleanArray` of matches plus the set of folders that still have a child),
  and a blank query returns the incoming list without touching it.
- A folder with no matching machine disappears; an open folder shows only its
  matching machines.
- Dragging is disabled while a query is active. The saved arrangement
  (`LibraryArranger`) is never written from a filtered list, so a search cannot
  reorder or drop machines.
- A query with no match shows "No machine matches “…”" instead of an empty
  library.
- Closing the field with the same top-bar button (or the × in the field) clears
  the query.

## Code

- `app/src/main/java/app/aemu/ui/LibrarySearch.kt`: `words`, `matches`,
  `filterRows`, `filterImages`, plus the `LibrarySearchField` and
  `LibrarySearchEmpty` composables.
- `app/src/main/java/app/aemu/ui/MainActivity.kt`: the top-bar toggle, the
  field in the grid / list / 3D layouts, and the drag guard.
- `app/src/test/java/app/aemu/ui/LibrarySearchTest.kt`: the matching rules and
  the folder dropping, on the JVM.

No native binary is involved; behaviour applies at once.
