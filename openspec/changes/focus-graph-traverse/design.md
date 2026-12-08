# Design

## Context

Zobacz `proposal.md` — Why. Obecny stan i ograniczenia kształtujące podejście:

- `shared/.../traverse/focus/FocusGraph.scala` zawiera `traverse` z `???` oraz błędem składni w sygnaturze; `FocusGraph.edges` również jest `???`.
- `GraphView` jest monadyczny (`M[_]`), a operacje na węzłach i krawędziach (`node`, `edges`, `getNodeWeight`, `getEdgeWeight`) zwracają `M[...]`. Implementacja musi być ogólna względem monady.
- `GraphView.EdgeInfo` przechowuje orientację `srcNode`/`dstNode`, a `GraphView.Direction` wspiera `FORWARD`, `BACKWARD`, `BIDIRECT`.
- `FocusGraph` ma `NodeId = String`, mimo że bazowy `NodeId` może być dowolnym typem `NI`.
- Brak istniejących testów; w projekcie dostępny jest `utest` (shared) oraz `scalatest` (JVM).

## Goals / Non-Goals

**Goals:**

- Poprawna, deterministyczna implementacja `traverse` odporna na cykle i krawędzie w obrębie warstwy.
- Zachowanie bilansu focusu w warstwie, obsługa `layerCutOff`, `focusCutOff` i globalnej renormalizacji.
- Spójność grafu wynikowego: każdy pozostawiony węzeł jest osiągalny z węzła startowego.
- Kierunek trawersowania konfigurowalny przez `TraverseOptions.direction` (domyślnie `BIDIRECT`).
- Uczynienie wyniku użytecznym: `FocusGraph.edges` i obsługa designatorów węzłów.
- Testy jednostkowe pokrywające normalizację, cutoffy, przycinanie i kierunki.

**Non-Goals:**

- Zmiany w `GraphView`, `Graph` i `WeightedGraphView` poza tym, co konieczne.
- Naprawa istniejącego rekurencyjnego `Graph.node(Int)` dla wszystkich grafów.
- Optymalizacje pod grafy o bardzo dużej skali (np. drzewa dominatorów).
- Wizualizacja, serializacja i trwałość grafu wynikowego.

## Decisions

### 1. Interpretacja normalizacji

Opis mówi o dzieleniu sum focusów przez focus warstwy, co byłoby sprzeczne z późniejszym warunkiem równości sumy focusów z focusem warstwy. Przyjmujemy normalizację skalową:

```
f_i = P_i * T_d / sum(P)
```

gdzie `P_i` to focus wstępny elementu, a `T_d` to focus przynależny warstwie. Dzięki temu suma focusów elementów zbioru wynosi dokładnie `T_d`, co jest wymagane przy korekcie po `layerCutOff`.

Alternatywa (dosłowne dzielenie przez `T_d`) została odrzucona, bo nie zachowuje bilansu focusu i przeczy warunkowi korekty.

### 2. Focus warstwy i bilans

```
T(0) = 1
T(d) = T(d-1) * (1 - focusDecay)
```

Krawędzie warstwy `d` normalizujemy do `T(d)`, a węzły warstwy `d+1` do `T(d+1)`. Decay następuje więc na przejściu węzły -> krawędzie -> węzły następnej warstwy, a strata focusu jest jawna. Suma wstępna równa zero (np. zerowe wagi) daje focus 0 wszystkim elementom zbioru; elementy te są następnie eliminowane przez `layerCutOff`.

### 3. Krawędzie w obrębie warstwy

Krawędź, której oba końce są w warstwie `d`, należy do krawędzi warstwy `d` i ma `depth = d`. Nie tworzy nowego węzła i nie może być jedynym połączeniem z warstwą poprzednią. Jej wstępny focus to suma wkładów końców widocznych w danym kierunku:

- `BIDIRECT`: `w_e * (f_u + f_v)`,
- `FORWARD`: `w_e * f_src`,
- `BACKWARD`: `w_e * f_dst`,
- pętla własna: wkład liczony raz.

Alternatywa (pomijanie takich krawędzi) została odrzucona przez użytkownika; uwzględnienie ich wymaga dodania `depth` do `FocusEdgeData`.

### 4. Kierunek trawersowania

`TraverseOptions` zyskuje pole `direction: Direction = BIDIRECT`. Trawersowanie korzysta z `baseGraphView.edges(nodeInfo, direction)`. Relacja przejścia jest zgodna z kierunkiem: dla `FORWARD` przechodzimy ze źródła do celu, dla `BACKWARD` z celu do źródła, dla `BIDIRECT` w obie strony.

Spójność po przycinaniu definiujemy jako osiągalność każdego pozostawionego węzła z węzła startowego po relacji przejścia (niekoniecznie po orientacji `src`/`dst`). Dla `BIDIRECT` jest to równoważne ścieżkom do startu; dla `FORWARD`/`BACKWARD` jest naturalnym uogólnieniem.

### 5. Sekwencyjna eliminacja krawędzi przez layerCutOff

Krawędzie rozpatrujemy sekwencyjnie i po każdym usunięciu aktualizujemy zbiór pozostałych krawędzi. Dzięki temu reguła „jedynego połączenia” nie zawodzi również wtedy, gdy węzeł ma kilka krawędzi poniżej `layerCutOff`: pierwsze krawędzie mogą zostać usunięte jako niejedyne, ale ostatnia krawędź łącząca pozostawiony węzeł z warstwą poprzednią staje się jedyną i zostaje zachowana. Warunek silniejszy nie jest potrzebny.

Kolejność rozpatrywania jest deterministyczna: krawędzie sortujemy rosnąco po focusie, aby w razie konieczności zachować krawędź o najwyższym focusie. Po zakończeniu eliminacji renormalizujemy wszystkie pozostałe krawędzie warstwy do `T(d)`.

### 6. Przycinanie: struktury sumy ścieżek per węzeł

Przycinanie realizujemy zgodnie z pierwotną propozycją, ale ze strukturami ścieżek prowadzonymi **osobno dla każdego pozostawionego węzła** (nie dla całej warstwy). Dla węzła `w` struktura `P_w` opisuje sumę wszystkich ścieżek łączących `w` z węzłem początkowym w bieżącym grafie wynikowym:

- dla każdej warstwy `k ≤ depth(w)` przechowujemy zbiór węzłów `N_k(w)` i zbiór krawędzi `E_k(w)`, które leżą na co najmniej jednej takiej ścieżce,
- ścieżki są liczone w relacji przejścia zgodnej z `direction`; krawędzie same-layer w warstwie `k` wchodzą do `E_k(w)`,
- struktura jest sumą ścieżek, a nie pojedynczą ścieżką witness. Po usunięciu elementu nie szukamy nowej ścieżki poza `P_w`: każda alternatywa już w `P_w` była. Przycinamy `P_w` do elementów, które nadal leżą na jakiejś ścieżce, i sprawdzamy, czy `w` nadal jest połączony z początkiem.

Kolejność: od `d = D` (najgłębsza warstwa) w dół do `0`. Dla warstwy `d`:

- dla `d = D`: usuń bezwarunkowo węzły z `focus < focusCutOff` wraz z incydentnymi krawędziami, następnie zbuduj `P_w` dla pozostałych węzłów warstwy `D`;
- dla `d < D`: najpierw zbuduj `P_w` dla pozostawionych węzłów warstwy `d` (potrzebne, bo krawędzie same-layer mogą czynić jedne węzły tej warstwy zależnymi od innych), następnie rozpatrz usunięcie węzłów warstwy `d` z `focus < focusCutOff`, aktualizując struktury;
- na końcu warstwy `d` rozpatrz krawędzie `depth = d`: same-layer w `d` oraz cross-layer `d → d+1`. Krawędzie wchodzące do warstwy `d` mają `depth = d-1` i są rozpatrywane przy warstwie `d-1`.

Budowa `P_w` polega na przejściu wstecz od `w` po relacji przejścia w bieżącym grafie, ograniczonym do warstw `≤ depth(w)`, i pogrupowaniu odwiedzonych węzłów i krawędzi według warstw. Struktury głębszych warstw pozostają aktywne. Po każdej eliminacji aktualizujemy tylko te `P_w`, które zawierały usunięty element; indeks `element → {w}` pozwala znaleźć je bez skanowania grafu. Szybki warunek konieczny: w każdej warstwie `P_w` musi pozostać co najmniej jeden węzeł lub krawędź. To nie wystarcza, więc dodatkowo sprawdzamy spójne przejście przez wszystkie warstwy, np. przez przecięcie osiągalności od początku i od `w` wewnątrz `P_w`.

**Ponowna ocena kandydatów.** Usunięcie węzła `v` może sprawić, że kandydaci wcześniej zachowani wyłącznie ze względu na połączenie `v` z początkiem staną się usuwalni. Po usunięciu `v`:

- odrzucamy `P_v`,
- do kolejki wracają kwalifikujący się (`focus < focusCutOff`) sąsiedzi `v` z tej samej warstwy połączeni krawędzią same-layer, których wcześniej nie można było usunąć,
- ogólniej: śledzimy dla odrzuconego kandydata zbiór węzłów, których połączenie go blokowało, i requeue'ujemy kandydata, gdy wszystkie te węzły znikną.

Dlatego w przycinaniu „jedna próba na element” nie wystarcza: kandydat może stać się usuwalny po usunięciu węzła, który był powodem jego zachowania. Kolejka działa aż do ustabilizowania się wyniku; kolejność w obrębie warstwy jest deterministyczna (najpierw węzły, potem krawędzie, sortowanie po focusie i identyfikatorze).

Złożoność: element spoza wszystkich `P_w` jest odrzucany w `O(1)` dzięki indeksowi. Aktualizacja dotyczy tylko struktur zawierających usunięty element i kosztuje proporcjonalnie do ich rozmiaru, a nie do całego grafu. Pamięć to `O(Σ_w |P_w|)` (w najgorszym razie `O(V^2)`, zwykle znacznie mniej); ewentualne współdzielenie struktur można dodać później bez zmiany kontraktu. To wykorzystuje istniejący podział na warstwy i daje przewagę nad globalnym BFS na kandydata.

### 7. Pośredni model i konstrukcja wyniku

Trawersowanie buduje niemutowalne struktury:

- `TraversalNode(baseInfo: NodeInfo[NI, N], focus: Double, depth: Int)`,
- `TraversalEdge(baseInfo: EdgeInfo[EI, E, NI], focus: Double, depth: Int, srcNid: NI, dstNid: NI)`.

Dopiero po przycinaniu powstaje `FocusGraph`:

- `FocusNodeData(focus, baseNode, depth)`,
- `FocusEdgeData(focus, baseEdge, depth)` — pole `depth` dodane w tym change,
- `NodeInfo[String, ...]` i `EdgeInfo[String, ..., String]` z kluczami `String` tworzonymi z `NI.toString`/`EI.toString`,
- rejestr ID wykrywa kolizje `toString` i dodaje deterministyczny sufiks (`#1`, `#2`, ...).

Alternatywa: indeksy licznikowe. Odrzucona, bo utrudnia mapowanie wyniku na bazowy graf; `toString` z obsługą kolizji jest czytelniejszy i deterministyczny.

### 8. Obsługa designatorów i `edges()`

`FocusGraph.edges(nd, direction)` rozwiązuje designator do klucza `String` (obsługa `String`, `NodeInfo`, `Int`, funkcji predykatu) i filtruje krawędzie po `srcNode`/`dstNode`. Dodatkowo `node`/`edge` są nadpisywane tak, aby działały dla tych samych designatorów bez wchodzenia w rekurencyjny `Graph.node(Int)`.

### 9. Węzeł startowy i walidacja opcji

- `baseGraphView.node(startNode)` zwraca `None` -> pusty `FocusGraph` (zero węzłów i krawędzi), bez wyjątku.
- `focusDecay` musi należeć do `[0, 1)`, a `layerCutOff` i `focusCutOff` muszą być skończone i nieujemne; inaczej `IllegalArgumentException`.
- Wagi ujemne są poza kontraktem; implementacja używa `sum > 0` jako warunku normalizacji, więc zbiory o niedodatniej sumie dostają focus 0 i są eliminowane przez cutoff.

### 10. Implementacja monadyczna

Warstwy przetwarzamy pętlą ogona z akumulatorem w `M`:

1. Pobierz krawędzie wszystkich węzłów warstwy (`traverse`/`foldM` po `Vector`).
2. Zagreguj wstępne focusy krawędzi (mapa `EI -> Double`) i węzłów następnej warstwy (mapa `NI -> (NodeInfo, suma wstępna, waga)`).
3. Wykonaj czyste obliczenia normalizacji i cutoffów.
4. Dołącz zachowane elementy do akumulatora, ustaw następną warstwę.
5. Powtarzaj, dopóki następna warstwa nie jest pusta.

Kolejność elementów jest deterministyczna (sortowanie po ID bazowym przed przetwarzaniem), co stabilizuje wyniki i testy.

## Risks / Trade-offs

- `[Interpretacja normalizacji]` Opis można czytać jako dosłowne dzielenie przez focus warstwy -> Mitigacja: decyzja i uzasadnienie zapisane powyżej; testy sprawdzają sumy równe focusowi warstwy.
- `[Kolejność i ponowna ocena]` Wynik zależy od kolejności eliminacji i requeue -> Mitigacja: deterministyczna kolejność (warstwy od `D` w dół, w warstwie węzły potem krawędzie, sortowanie po focusie i identyfikatorze) oraz testy ponownej oceny same-layer.
- `[Rozmiar struktur P_w]` Suma ścieżek per węzeł może rosnąć do `O(V^2)` -> Mitigacja: budowa tylko dla pozostawionych węzłów, aktualizacja tylko struktur zawierających usunięty element; ewentualne współdzielenie struktur bez zmiany kontraktu.
- `[Wielokrotna ocena kandydata]` Requeue może powodować wielokrotne sprawdzenie tego samego kandydata -> Mitigacja: kolejka zależności i monotoniczne przycinanie struktur; liczba requeue ograniczona liczbą usuniętych blokujących węzłów.
- `[Kolizje toString]` -> Mitigacja: rejestr ID z sufiksem.
- `[Wagi ujemne]` -> Mitigacja: poza kontraktem; niedodatnie sumy dają focus 0 i eliminację.
- `[Zmiana API]` `FocusEdgeData` i `TraverseOptions` zyskują pola -> Mitigacja: aktualizacja wszystkich użyć w repozytorium; brak external consumers w tym projekcie.

## Migration Plan

Zmiana biblioteczna w repozytorium; brak migracji danych. Należy zaktualizować wszystkie konstrukcje `FocusEdgeData` i `TraverseOptions` w kodzie oraz testach. Rollback polega na przywróceniu poprzedniej wersji pliku `FocusGraph.scala` (metoda `traverse` pozostaje wtedy niezaimplementowana).

## Open Questions

Brak.
