# Proposal

## Why

`FocusGraph.traverse()` jest obecnie niezaimplementowane (`???`), przez co nie da się wyznaczyć podgrafu skupionego wokół węzła startowego na podstawie wag i rozchodzącego się focusu. Bez tej metody `FocusGraph` nie realizuje swojego podstawowego zadania, a projekt nie kompiluje się z powodu błędu składni w sygnaturze metody.

## What Changes

- Implementacja `FocusGraph.traverse` w dwóch etapach: trawersowanie warstwowe budujące graf trawersowania oraz przycinanie redukujące go do grafu wynikowego.
- Dodanie `direction` do `TraverseOptions` (domyślnie `BIDIRECT`), aby sterować kierunkiem podążania po krawędziach.
- Rozszerzenie `FocusEdgeData` o numer warstwy (`depth`), potrzebny do obsługi krawędzi w obrębie tej samej warstwy i przycinania od najgłębszej warstwy.
- Obsługa krawędzi tej samej warstwy: są one krawędziami warstwy, ale nie prowadzą do nowych węzłów; focus takiej krawędzi jest sumą wkładów z obu jej końców.
- Normalizacja focusów węzłów i krawędzi do focusu przynależnego warstwie, z korektą po odrzuceniu elementów przez `layerCutOff`.
- Przycinanie elementów z focusem poniżej `focusCutOff` z zachowaniem spójności: każdy pozostawiony węzeł musi pozostać osiągalny z węzła startowego.
- Końcowa globalna renormalizacja focusów wszystkich węzłów i krawędzi poza węzłem startowym.
- Naprawa istniejącego błędu składni w sygnaturze `traverse` oraz implementacja `FocusGraph.edges`, aby wynikowy graf był w pełni użyteczny.
- Testy jednostkowe dla trawersowania, normalizacji, cutoffów i przycinania.

## Capabilities

### New Capabilities

- `graph-focus-traversal`: warstwowe trawersowanie ważonego `GraphView` z rozchodzeniem się focusu, normalizacją, cutoffami, przycinaniem z zachowaniem spójności i globalną renormalizacją.

### Modified Capabilities

Brak — projekt nie ma jeszcze zdefiniowanych specyfikacji.

## Impact

- `shared/src/main/scala/com/github/skac112/euler/traverse/focus/FocusGraph.scala`: implementacja `traverse`, rozszerzenie `FocusEdgeData` i `TraverseOptions`, implementacja `edges`.
- Nowe testy w `shared/src/test/scala/...` (utest, cross JVM/JS).
- Brak nowych zależności; wykorzystywane są istniejące `cats-core` i `utest`.
- Publiczne API `FocusGraph` zmienia się poprzez dodanie pola `depth` do `FocusEdgeData` i pola `direction` do `TraverseOptions`.
