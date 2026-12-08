# Design

## Context

Zobacz `proposal.md` — Why. Obecny stan i ograniczenia kształtujące podejście:

- `GraphView` jest monadyczny (`M[_]`), a operacje na węzłach i krawędziach zwracają `M[...]`; implementacja musi być ogólna względem monady.
- `GraphView.EdgeInfo` przechowuje orientację `srcNode`/`dstNode`, a `GraphView.Direction` wspiera `FORWARD`, `BACKWARD`, `BIDIRECT`.
- `FocusGraph` ma `NodeId = String`, mimo że bazowy `NodeId` może być dowolnym typem `NI`.
- Trawersowanie ma być ograniczone przez `maxAnalyzedNodes`, a debugInfo ma być opcjonalne.

## Goals / Non-Goals

**Goals:**

- Deterministyczne trawersowanie warstwowe z focusem wyznaczanym bezpośrednio, bez normalizacji warstwowej i globalnej.
- Konfigurowalny czynnik podziału focusu (`focusDivisionFactor`).
- Obsługa krawędzi same-layer z pojedynczym, deterministycznym wkładem.
- Progi `layerCutOff` i `focusCutOff` działające na surowych focusach.
- Opcjonalne przycinanie (`skipPruning`) i limit analizowanych węzłów (`maxAnalyzedNodes`).
- Opcjonalne debugInfo dla grafu trawersowania i grafu wynikowego.
- Testy jednostkowe wszystkich powyższych zachowań.

**Non-Goals:**

- Normalizacja focusu do sumy warstwy lub globalnej sumy.
- Zmiany w `GraphView`, `Graph` i `WeightedGraphView` poza tym, co konieczne.
- Wizualizacja, serializacja i trwałość grafu wynikowego.

## Decisions

### 1. Model focusu

Focus węzła startowego wynosi `1.0`. Dla analizowanego węzła `u` z `N` rozpatrywanymi krawędziami wychodzącymi do następnej lub tej samej warstwy, focus krawędzi `e` wynosi:

```text
factor = N ^ focusDivisionFactor
focus(e) = (focus(u) * weight(e) * (1 - focusDecay)) / factor
```

`focusDivisionFactor` należy do `[0, 1]`, domyślnie `1`. Dla `N = 0` nie ma krawędzi do policzenia.

Focus węzła następnej warstwy to:

```text
focus(v) = weight(v) * suma focusów krawędzi incydentnych z v
```

Focus nie jest później normalizowany ani korygowany.

Alternatywa: normalizacja do sumy warstwy i globalna renormalizacja. Odrzucona przez użytkownika; focus ma być bezpośrednim wynikiem wzorów.

### 2. Krawędzie same-layer

Krawędź łącząca dwa węzły tej samej warstwy ma `depth` równej tej warstwie i nie tworzy nowego węzła. Jej focus jest **pojedynczym** wkładem wybranego deterministycznie końca:

- `FORWARD`: wkład końca źródłowego, jeśli jest rozpatrywany,
- `BACKWARD`: wkład końca docelowego, jeśli jest rozpatrywany,
- `BIDIRECT`: spośród dostępnych wkładów wybierany jest wkład końca o mniejszym identyfikatorze w porządku `toString`.

Liczba rozpatrywanych krawędzi `N` dla węzła obejmuje wszystkie jego krawędzie wychodzące do następnej lub tej samej warstwy, także te, których wkład nie został wybrany dla krawędzi same-layer.

### 3. Kierunek i warstwy

`direction` steruje kierunkiem przejścia; `baseGraphView.edges(nodeInfo, direction)` zwraca odpowiednie krawędzie. Warstwy są wyznaczane od startu; każdy węzeł należy do co najwyżej jednej warstwy. Krawędzie prowadzące do wcześniejszych warstw są pomijane przy analizie.

Spójność po przycinaniu definiujemy jako osiągalność każdego pozostawionego węzła z węzła startowego po relacji przejścia.

### 4. Cutoffy bez renormalizacji

`layerCutOff` usuwa węzły i krawędzie o focusie poniżej progu już podczas trawersowania. Dla krawędzi prowadzących do następnej warstwy zachowywana jest co najmniej jedna krawędź łącząca pozostawiony węzeł z warstwą poprzednią. `focusCutOff` usuwa elementy podczas przycinania z zachowaniem spójności.

Po usunięciu elementów focusy pozostałych elementów nie są renormalizowane ani korygowane.

### 5. Limit analizowanych węzłów

`maxAnalyzedNodes` (domyślnie 1000; 0 lub ujemna = brak limitu) ogranicza liczbę rozwiniętych węzłów. Węzeł startowy liczy się do limitu. Analiza węzła jest atomowa; w obrębie warstwy analizowany jest deterministyczny prefiks mieszczący się w budżecie.

Jeśli budżet wyczerpie się w środku warstwy, trawersowanie kończy się po przeanalizowaniu prefiksu. Nieprzeanalizowane węzły bieżącej warstwy zachowują dotychczasowy focus; focusy przeanalizowanych krawędzi i odkrytych węzłów następnej warstwy są wyznaczane normalnymi wzorami, bez dodatkowej normalizacji.

### 6. Opcjonalne przycinanie

`skipPruning: Boolean = false`. Gdy `true`, etap przycinania jest pomijany, a graf wynikowy jest grafem trawersowania; `focusCutOff` nie wpływa na wynik. Gdy `false`, działa przycinanie opisane w §7.

### 7. Przycinanie na strukturach ścieżek

Przycinanie odbywa się od najgłębszej warstwy w dół. Dla każdego pozostawionego węzła `w` utrzymywana jest struktura `P_w` będąca sumą wszystkich ścieżek łączących `w` z początkiem:

- dla każdej warstwy `k ≤ depth(w)` przechowywane są zbiory węzłów i krawędzi na co najmniej jednej ścieżce,
- po usunięciu elementu struktury zawierające go są przycinane do elementów, które nadal leżą na ścieżce; nie szukamy ścieżek poza starą strukturą,
- element jest usuwany tylko wtedy, gdy żaden pozostawiony węzeł nie traci połączenia z początkiem,
- po usunięciu węzła kandydaci z tej samej warstwy, którzy byli blokowani przez ten węzeł, są ponownie oceniani,
- kolejność jest deterministyczna: warstwy od najgłębszej, w warstwie węzły potem krawędzie, sortowanie po focusie i identyfikatorze.

### 8. DebugInfo

`TraverseOptions.addDebugInfo: Boolean = false`. `FocusGraph` zyskuje pole `debugInfo: Option[DebugInfo]`:

- `None`, gdy debugInfo jest wyłączone,
- `Some(DebugInfo(...))`, gdy jest włączone, także dla pustego wyniku.

Model:

```scala
case class DebugInfo(
  analyzedNodes: Int,
  analyzedEdges: Int,
  traversal: GraphDebugInfo,
  result: GraphDebugInfo)

case class GraphDebugInfo(
  nodeCount: Int,
  edgeCount: Int,
  nodeWeightMin: Double,
  nodeWeightMax: Double,
  nodeWeightAverage: Double,
  nodeWeightVariance: Double,
  edgeWeightMin: Double,
  edgeWeightMax: Double,
  edgeWeightAverage: Double,
  edgeWeightVariance: Double,
  layers: Vector[LayerDebugInfo])

case class LayerDebugInfo(
  depth: Int,
  nodeCount: Int,
  edgeCount: Int,
  nodeFocusSum: Double,
  nodeFocusMin: Double,
  nodeFocusMax: Double,
  nodeFocusAverage: Double,
  nodeFocusVariance: Double,
  edgeFocusSum: Double,
  edgeFocusMin: Double,
  edgeFocusMax: Double,
  edgeFocusAverage: Double,
  edgeFocusVariance: Double)
```

Definicje:

- `analyzedNodes`: unikalne rozwinięte węzły bazowe; start liczy się.
- `analyzedEdges`: unikalne krawędzie bazowe sprawdzone podczas analizy węzłów (deduplikacja po `EdgeId`).
- Sekcja `traversal`: graf trawersowania przed przycinaniem.
- Sekcja `result`: graf wynikowy (po przycinaniu lub bez niego, gdy `skipPruning = true`).
- `layers`: depths od `0` do maksymalnego depth danego grafu; puste warstwy mają zerowe liczności i statystyki.
- Statystyki wag: wagi bazowe, wariancja populacyjna; dla pustego zbioru `0.0`.
- Statystyki focusu: focusy bez normalizacji; wynik używa tych samych focusów co graf trawersowania dla ocalałych elementów.
- `nodeCount`/`edgeCount`: liczebność całego danego grafu.

Generowanie odbywa się tylko przy `addDebugInfo = true`; nie zmienia wyniku.

### 9. Budowa wyniku i designatory

`FocusGraph` powstaje z ocalałych elementów. Identyfikatory wyniku są typu `String` i powstają z identyfikatorów bazowych; kolizje `toString` są rozwiązywane deterministycznym sufiksem. `FocusNodeData` przechowuje focus, bazowy designator i depth; `FocusEdgeData` — focus, bazowy designator i depth.

`FocusGraph.edges(nd, direction)` obsługuje designatory `String`, `NodeInfo`, `Int` i predykat; `node`/`edge` są nadpisywane, aby uniknąć rekurencji `Graph.node(Int)`.

### 10. Walidacja opcji

- `focusDecay` w `[0, 1)`.
- `focusDivisionFactor` w `[0, 1]`.
- `layerCutOff` i `focusCutOff` skończone i nieujemne.
- `maxAnalyzedNodes` bez ograniczeń walidacyjnych; 0/ujemna = brak limitu.
- Niepoprawne wartości powodują `IllegalArgumentException`.

### 11. Implementacja monadyczna

Warstwy przetwarzamy pętlą ogona z akumulatorem w `M`:

1. Wyznacz prefiks węzłów warstwy mieszczący się w budżecie `maxAnalyzedNodes`.
2. Pobierz ich krawędzie (`traverse`/`foldM` po `Vector`).
3. Zagreguj focusy krawędzi według wzoru z §1, z pojedynczym wkładem dla same-layer.
4. Wyznacz focusy następnej warstwy jako waga * suma focusów krawędzi.
5. Zastosuj `layerCutOff` bez renormalizacji.
6. Dołącz zachowane elementy do akumulatora; zakończ przy pustej następnej warstwie lub wyczerpaniu budżetu.
7. Jeśli `addDebugInfo`, zbierz liczniki i dane do statystyk.

Kolejność elementów jest deterministyczna (sortowanie po identyfikatorze bazowym), co stabilizuje wyniki i testy.

## Risks / Trade-offs

- `[Brak normalizacji]` Focusy mogą przybierać wartości zależne od liczby krawędzi i wag; to zamierzone -> Mitigacja: testy wzoru i `focusDivisionFactor`.
- `[Same-layer single contribution]` Jeden z końców nie wpływa na focus krawędzi -> Mitigacja: deterministyczny wybór końca i testy.
- `[Limit analizowanych węzłów]` Częściowa warstwa może zawierać nieprzeanalizowane węzły -> Mitigacja: zachowują dotychczasowy focus; testy sum i struktury.
- `[Przycinanie]` Dynamiczne usuwanie i ponowna ocena kandydatów -> Mitigacja: struktury ścieżek per węzeł, deterministyczna kolejność i testy mostów.
- `[DebugInfo]` Narzut zbierania danych -> Mitigacja: domyślnie wyłączone; zbieranie tylko po włączeniu.
- `[Zmiana API]` Nowe pola w `TraverseOptions`, `FocusGraph`, `GraphDebugInfo` -> Mitigacja: wartości domyślne i aktualizacja użyć w repozytorium.

## Migration Plan

Zmiana biblioteczna w repozytorium; brak migracji danych. Należy zaktualizować konstrukcje `TraverseOptions` i `FocusGraph` w kodzie oraz testach. Rollback polega na przywróceniu poprzedniej wersji `FocusGraph.scala` i powiązanych testów.

## Open Questions

Brak.
