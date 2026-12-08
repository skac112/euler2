# Proposal

## Why

`FocusGraph.traverse()` jest obecnie niezaimplementowane (`???`), przez co nie da się wyznaczyć podgrafu skupionego wokół węzła startowego na podstawie wag i rozchodzącego się focusu. Bez tej metody `FocusGraph` nie realizuje swojego podstawowego zadania, a projekt nie kompiluje się z powodu błędu składni w sygnaturze metody. Dodatkowo trawersowanie dużego grafu może być nieograniczenie kosztowne, więc potrzebny jest konfigurowalny limit analizowanych węzłów.

## What Changes

- Implementacja `FocusGraph.traverse` w dwóch etapach: trawersowanie warstwowe budujące graf trawersowania oraz przycinanie redukujące go do grafu wynikowego.
- Dodanie `direction` do `TraverseOptions` (domyślnie `BIDIRECT`), aby sterować kierunkiem podążania po krawędziach.
- Dodanie `maxAnalyzedNodes` do `TraverseOptions` (domyślnie 1000; 0 lub wartość ujemna = brak limitu) i przerywanie trawersowania po analizie limitu węzłów z zachowaniem spójnego wyznaczania focusów bieżącej warstwy.
- Dodanie `addDebugInfo` do `TraverseOptions` (domyślnie `false`) oraz struktur `DebugInfo`, `GraphDebugInfo` i `LayerDebugInfo` do wyniku `traverse()`. DebugInfo zawiera liczbę przeanalizowanych węzłów i krawędzi, liczby węzłów i krawędzi obu grafów, statystyki wag oraz focusów dla grafu trawersowania i grafu wynikowego, z podziałem na warstwy.
- Rozszerzenie `FocusEdgeData` o numer warstwy (`depth`), potrzebny do obsługi krawędzi w obrębie tej samej warstwy i przycinania od najgłębszej warstwy.
- Obsługa krawędzi tej samej warstwy: są one krawędziami warstwy, ale nie prowadzą do nowych węzłów; focus takiej krawędzi jest pojedynczym wkładem wybranego deterministycznie końca.
- Nowy model focusu bez normalizacji: focus krawędzi wychodzącej do następnej lub tej samej warstwy wynosi `(focus węzła * waga krawędzi * (1 - focusDecay)) / (liczba rozpatrywanych krawędzi ^ focusDivisionFactor)`.
- Dodanie `focusDivisionFactor` do `TraverseOptions` (zakres `[0, 1]`, domyślnie `1`).
- Focus węzła następnej warstwy to waga węzła razy suma focusów krawędzi incydentnych; bez normalizacji warstwowej.
- Brak końcowej normalizacji globalnej; focusy wyniku są focusami wyznaczonymi w trawersowaniu.
- Przycinanie elementów z focusem poniżej `focusCutOff` z zachowaniem spójności: każdy pozostawiony węzeł musi pozostać osiągalny z węzła startowego.
- Dodanie `skipPruning` do `TraverseOptions` (domyślnie `false`) umożliwiającego pominięcie etapu przycinania.
- Naprawa istniejącego błędu składni w sygnaturze `traverse` oraz implementacja `FocusGraph.edges`, aby wynikowy graf był w pełni użyteczny.
- Testy jednostkowe dla trawersowania, focusu, współczynnika podziału, cutoffów, przycinania i debugInfo.

## Capabilities

### New Capabilities

- `graph-focus-traversal`: warstwowe trawersowanie ważonego `GraphView` z rozchodzeniem się focusu, współczynnikiem podziału focusu, limitem analizowanych węzłów, opcjonalnym debugInfo, cutoffami, opcjonalnym przycinaniem z zachowaniem spójności i bez normalizacji focusu.

### Modified Capabilities

Brak — projekt nie ma jeszcze zdefiniowanych specyfikacji.

## Impact

- `shared/src/main/scala/com/github/skac112/euler/traverse/focus/FocusGraph.scala`: implementacja `traverse`, rozszerzenie `FocusEdgeData` i `TraverseOptions`, implementacja `edges`.
- Nowe testy w `shared/src/test/scala/...` (utest, cross JVM/JS).
- Brak nowych zależności; wykorzystywane są istniejące `cats-core` i `utest`.
- Publiczne API `FocusGraph` zmienia się poprzez dodanie pola `depth` do `FocusEdgeData`, pola `debugInfo: Option[DebugInfo]` do `FocusGraph` oraz pól `direction`, `maxAnalyzedNodes`, `focusDivisionFactor`, `addDebugInfo` i `skipPruning` do `TraverseOptions`.
- Nowe publiczne typy debugInfo: `DebugInfo`, `GraphDebugInfo` i `LayerDebugInfo`.
