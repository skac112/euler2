# Tasks

## 1. API, model i fixture testowy

- [x] 1.1 Dodać `direction` do `TraverseOptions` (domyślnie `BIDIRECT`) i zaktualizować `defaultTraverseOptions`; weryfikacja: `sbt eulerJVM/compile` przechodzi.
- [x] 1.2 Dodać `depth` do `FocusEdgeData` i zaktualizować dopasowania w `getEdgeWeight`; weryfikacja: kompilacja oraz test konstrukcji `FocusEdgeData`.
- [x] 1.3 Naprawić sygnaturę `traverse` i dodać walidację opcji `focusDecay`, cutoffów oraz `focusDivisionFactor`; weryfikacja: testy oczekują `IllegalArgumentException` dla niepoprawnych opcji.
- [x] 1.4 Dodać w `shared/src/test` fixture `TestWeightedGraphView` z węzłami, krawędziami, wagami, cyklem same-layer i obsługą kierunków; weryfikacja: testy sąsiedztwa dla `FORWARD`, `BACKWARD` i `BIDIRECT`.
- [x] 1.5 Dodać `maxAnalyzedNodes: Int = 1000` do `TraverseOptions` i `defaultTraverseOptions`; weryfikacja: test domyślnej wartości oraz 0/wartości ujemnej jako braku limitu.
- [x] 1.6 Dodać `addDebugInfo: Boolean = false`, pole `debugInfo: Option[DebugInfo]` do `FocusGraph` oraz typy `DebugInfo`, `GraphDebugInfo` i `LayerDebugInfo`; weryfikacja: testy `None`/`Some`.
- [x] 1.7 Dodać `focusDivisionFactor: Double = 1.0` (zakres `[0, 1]`) i `skipPruning: Boolean = false` do `TraverseOptions`; weryfikacja: testy wartości domyślnych i walidacji `focusDivisionFactor`.

## 2. Trawersowanie i model focusu

- [x] 2.1 Zaimplementować odkrywanie warstw od węzła startowego: depth, visited, pomijanie krawędzi do poprzednich warstw; weryfikacja: testy warstw i braku duplikatów.
- [x] 2.2 Zaimplementować wzór focusu krawędzi: `(focus węzła * waga krawędzi * (1 - focusDecay)) / (N ^ focusDivisionFactor)`; weryfikacja: testy wartości dla `focusDivisionFactor = 0` i `1`.
- [x] 2.3 Zaimplementować pojedynczy, deterministyczny wkład dla krawędzi same-layer (mniejszy identyfikator końca przy `BIDIRECT`); weryfikacja: test focusu krawędzi same-layer.
- [x] 2.4 Zaimplementować focus węzła następnej warstwy jako waga * suma focusów krawędzi, bez normalizacji; weryfikacja: testy focusów węzłów.
- [x] 2.5 Usunąć normalizację warstwową, globalną i korekty focusów po cutoffach; weryfikacja: testy braku skalowania focusów.
- [x] 2.6 Zaimplementować `layerCutOff` dla węzłów i krawędzi bez renormalizacji, z zachowaniem co najmniej jednego połączenia z warstwą poprzednią; weryfikacja: testy eliminacji i mostu.
- [x] 2.7 Zaimplementować budżet `maxAnalyzedNodes`: licznik od startu, analiza prefiksu warstwy, zatrzymanie przed przekroczeniem limitu i zachowanie focusów nieprzeanalizowanych węzłów; weryfikacja: testy limitu 1, środka i granicy warstwy.
- [x] 2.8 Obsłużyć zakończenie trawersowania przy pustej warstwie oraz brak węzła startowego; weryfikacja: testy pustego wyniku.
- [x] 2.9 Zbudować akumulator grafu trawersowania z warstwami, krawędziami i depth; weryfikacja: test pełnego grafu trawersowania.

## 3. Przycinanie, wynik i debugInfo

- [x] 3.1 Zaimplementować struktury `P_w` (suma ścieżek per węzeł) i indeks `element -> {w}`; weryfikacja: testy przycinania z krawędziami same-layer.
- [x] 3.2 Zaimplementować przycinanie krawędzi i węzłów od najgłębszej warstwy z zachowaniem spójności i ponowną oceną kandydatów; weryfikacja: testy zbędnej krawędzi, mostu i węzła na jedynej ścieżce.
- [x] 3.3 Zaimplementować `skipPruning` do pomijania etapu przycinania; weryfikacja: test porównuje wynik z przycinaniem i bez.
- [x] 3.4 Zbudować `FocusGraph` bez globalnej normalizacji: focusy wynikowe są focusami trawersowania ocalałych elementów; weryfikacja: testy focusów wyniku.
- [x] 3.5 Zaimplementować `FocusGraph.edges` oraz designatory `node`/`edge`; weryfikacja: testy `FORWARD`, `BACKWARD`, `BIDIRECT`.
- [x] 3.6 Zbierać `analyzedNodes` i `analyzedEdges` z respektowaniem `maxAnalyzedNodes`; weryfikacja: testy liczników.
- [x] 3.7 Dodać `nodeCount`, `edgeCount` do `GraphDebugInfo` oraz statystyki wag i warstw dla sekcji `traversal` i `result`; weryfikacja: testy liczebności, min/max/avg/variance i warstw.
- [x] 3.8 Podłączyć `debugInfo: Option[DebugInfo]` do `FocusGraph` z obsługą pustego wyniku; weryfikacja: testy wyłączonego/włączonego debugInfo.

## 4. Weryfikacja integracyjna

- [x] 4.1 Uruchomić `sbt eulerJVM/test` i `sbt eulerJS/test`; weryfikacja: 20/20 testów przechodzi na obu platformach.
- [x] 4.2 Uruchomić `sbt eulerJVM/compile` i `sbt eulerJS/compile`; weryfikacja: kompilacja obu platform przechodzi.
- [x] 4.3 Uruchomić `openspec validate focus-graph-traverse --strict`; weryfikacja: walidacja przechodzi.
