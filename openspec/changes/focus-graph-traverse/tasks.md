# Tasks

## 1. Przygotowanie API, modelu i fixture'u testowego

- [x] 1.1 Dodać `direction` do `TraverseOptions` (domyślnie `GraphView.Direction.BIDIRECT`) i zaktualizować `defaultTraverseOptions`; weryfikacja: `sbt eulerJVM/compile` przechodzi.
- [x] 1.2 Dodać `depth` do `FocusEdgeData` i zaktualizować dopasowania w `getEdgeWeight`; weryfikacja: kompilacja oraz test konstrukcji `FocusEdgeData`.
- [x] 1.3 Naprawić sygnaturę `traverse` (błędny przecinek) i dodać walidację opcji (`focusDecay` w `[0,1)`, cutoffy skończone i nieujemne); weryfikacja: test jednostkowy oczekuje `IllegalArgumentException` dla niepoprawnych opcji.
- [x] 1.4 Dodać w `shared/src/test` fixture `TestWeightedGraphView` z węzłami, krawędziami, wagami, cyklem tej samej warstwy i obsługą kierunków; weryfikacja: test pomocniczy sprawdza sąsiedztwo dla `FORWARD`, `BACKWARD` i `BIDIRECT`.

## 2. Trawersowanie

- [x] 2.1 Zaimplementować odkrywanie warstw od węzła startowego: depth, visited, pomijanie krawędzi do poprzednich warstw; weryfikacja: test sprawdza focus 1/depth 0 startu, warstwę 1 i brak duplikatów węzłów w warstwach.
- [x] 2.2 Zaimplementować wstępne focusy krawędzi z uwzględnieniem kierunku, w tym krawędzi tej samej warstwy i sumowania wkładów obu końców; weryfikacja: test porównuje focusy wstępne dla `BIDIRECT`, `FORWARD` i `BACKWARD`.
- [x] 2.3 Zaimplementować wstępne focusy węzłów następnej warstwy jako waga węzła razy suma focusów incydentnych krawędzi warstwy; weryfikacja: test dla węzła z wieloma krawędziami.
- [x] 2.4 Zaimplementować normalizację do focusu warstwy (`T(0)=1`, `T(d)=T(d-1)*(1-focusDecay)`) oraz obsługę sumy zero; weryfikacja: test sprawdza sumy focusów krawędzi i węzłów oraz zerowe wagi.
- [x] 2.5 Zaimplementować `layerCutOff` dla węzłów z renormalizacją pozostałych focusów i zakończeniem przy pustej warstwie; weryfikacja: test eliminacji części i wszystkich węzłów warstwy.
- [x] 2.6 Zaimplementować sekwencyjne stosowanie `layerCutOff` dla krawędzi: eliminacja krawędzi do usuniętych węzłów, zachowanie co najmniej jednej krawędzi łączącej pozostawiony węzeł z warstwą poprzednią i renormalizacja; weryfikacja: test krawędzi zbędnej, jedynego połączenia i kilku krawędzi poniżej progu.
- [x] 2.7 Zbudować akumulator grafu trawersowania i zakończyć trawersowanie przy pustej następnej warstwie; weryfikacja: test pełnego grafu trawersowania dla przykładowego grafu (warstwy, krawędzie, depth).
- [x] 2.8 Obsłużyć nieistniejący węzeł startowy przez zwrócenie pustego `FocusGraph`; weryfikacja: test sprawdza zero węzłów i zero krawędzi.

## 3. Przycinanie i budowa grafu wynikowego

- [x] 3.1 Zaimplementować struktury `P_w` (suma ścieżek per pozostawiony węzeł, zbiory `N_k(w)`/`E_k(w)` per warstwa) i indeks `element -> {w}`; weryfikacja: test budowy struktur dla grafu z krawędziami same-layer.
- [x] 3.2 Zaimplementować przycinanie krawędzi `depth = d` od najgłębszej warstwy: aktualizacja tylko struktur zawierających krawędź, szybki warunek niepustości warstw i dokładne sprawdzenie połączenia; weryfikacja: test usuwa zbędną krawędź i zachowuje most.
- [x] 3.3 Zaimplementować przycinanie węzłów `focus < focusCutOff` od najgłębszej warstwy z aktualizacją struktur; weryfikacja: test usuwa zbędny węzeł i zachowuje węzeł na jedynej ścieżce.
- [x] 3.4 Zaimplementować kolejkę ponownej oceny: po usunięciu węzła requeue sąsiadów same-layer i kandydatów zależnych; weryfikacja: test, w którym sąsiad same-layer staje się usuwalny dopiero po usunięciu blokującego węzła.
- [x] 3.5 Zaimplementować globalną renormalizację focusów węzłów poza startem i wszystkich krawędzi do sumy focusów warstw 1..maxDepth; weryfikacja: test sprawdza sumę i focus startu równy 1.
- [x] 3.6 Zbudować `FocusGraph` z wynikowych elementów: stabilne identyfikatory `String` z obsługą kolizji, `baseNode`/`baseEdge`, `depth` oraz `srcNode`/`dstNode` wskazujące węzły wyniku; weryfikacja: test struktury danych i odwołań do elementów bazowych.
- [x] 3.7 Zaimplementować `FocusGraph.edges` oraz obsługę designatorów w `node`/`edge` (String, `NodeInfo`, `Int`, predykat); weryfikacja: testy zapytań o krawędzie dla `FORWARD`, `BACKWARD` i `BIDIRECT`.

## 4. Weryfikacja integracyjna

- [x] 4.1 Uruchomić `sbt eulerJVM/test` oraz `sbt eulerJS/test` (jeśli środowisko JS na to pozwala; w przeciwnym razie `sbt eulerJS/compile`); weryfikacja: wszystkie testy przechodzą lub kompilacja JS przechodzi.
- [x] 4.2 Uruchomić `sbt compile` i potwierdzić brak regresji kompilacji dla obu platform; weryfikacja: polecenie kończy się sukcesem.
- [x] 4.3 Uruchomić `openspec validate focus-graph-traverse --strict` i poprawić ewentualne ostrzeżenia; weryfikacja: walidacja kończy się sukcesem.

## Workflow follow-up

- Po akceptacji planu uruchomić workflow apply i zaimplementować zadania.
- Po zakończeniu implementacji i weryfikacji zarchiwizować zmianę.
