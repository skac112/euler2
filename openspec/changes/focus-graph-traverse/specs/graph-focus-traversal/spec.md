# Spec Delta

## Purpose

Warstwowe trawersowanie ważonego widoku grafu, w którym focus rozchodzi się od węzła startowego bez normalizacji, a wynikowy graf zawiera wyłącznie elementy istotne według progów focusu i zachowuje spójność połączeń z węzłem startowym.

## ADDED Requirements

### Requirement: Warstwowe trawersowanie od węzła startowego

Trawersowanie MUST przypisać węzłowi startowemu focus 1 i depth 0. Kolejne warstwy MUST być wyznaczane przez sąsiedztwo wzdłuż dozwolonych krawędzi, a każdy węzeł MUST należeć do co najwyżej jednej warstwy.

#### Scenario: Węzeł startowy

- **WHEN** trawersowanie rozpoczyna się od istniejącego węzła startowego
- **THEN** węzeł startowy ma focus 1 i depth 0 w wyniku

#### Scenario: Pierwsza warstwa sąsiadów

- **WHEN** węzeł startowy ma sąsiadów nieodwiedzonych wcześniej
- **THEN** sąsiedzi ci trafiają do warstwy 1, a nie do warstwy 0

#### Scenario: Węzeł tylko w jednej warstwie

- **WHEN** węzeł jest osiągalny z węzła startowego wieloma ścieżkami
- **THEN** węzeł występuje tylko w najwcześniejszej warstwie, w której został osiągnięty

### Requirement: Kierunek krawędzi trawersowania

Opcja `direction` MUST sterować kierunkiem podążania po krawędziach. Domyślnie MUST obowiązywać `BIDIRECT`; `FORWARD` MUST podążać po krawędziach wychodzących, a `BACKWARD` po wchodzących.

#### Scenario: Domyślny kierunek

- **WHEN** opcje nie określają kierunku
- **THEN** trawersowanie wykorzystuje krawędzie w obu kierunkach

#### Scenario: Kierunek FORWARD

- **WHEN** opcja `direction` ma wartość `FORWARD`
- **THEN** z węzła przetwarzane są wyłącznie krawędzie wychodzące, a węzły osiągane są przez ich końce docelowe

#### Scenario: Kierunek BACKWARD

- **WHEN** opcja `direction` ma wartość `BACKWARD`
- **THEN** z węzła przetwarzane są wyłącznie krawędzie wchodzące, a węzły osiągane są przez ich końce źródłowe

### Requirement: Limit analizowanych węzłów

Opcja `maxAnalyzedNodes` MUST ograniczać liczbę węzłów przeanalizowanych w trawersowaniu. Węzeł jest analizowany, gdy pobrano i przetworzono jego krawędzie incydentne; węzeł startowy liczy się jako analizowany. Wartość 0 lub ujemna MUST wyłączać limit. Domyślnie MUST wynosić 1000. Trawersowanie MUST przerwać przed analizą węzła, który przekroczyłby limit.

#### Scenario: Domyślny limit

- **WHEN** używane są domyślne opcje trawersowania
- **THEN** `maxAnalyzedNodes` wynosi 1000

#### Scenario: Limit wyłączony

- **WHEN** `maxAnalyzedNodes` ma wartość 0 lub ujemną
- **THEN** trawersowanie analizuje cały graf osiągalny z węzła startowego

#### Scenario: Węzeł startowy liczy się do limitu

- **WHEN** `maxAnalyzedNodes` wynosi 1
- **THEN** analizowany jest tylko węzeł startowy, a węzły pierwszej warstwy są odkryte, ale ich krawędzie nie są analizowane

#### Scenario: Limit osiągnięty w środku warstwy

- **WHEN** limit wyczerpuje się po przeanalizowaniu części węzłów warstwy
- **THEN** trawersowanie kończy się, nieprzeanalizowane węzły bieżącej warstwy zachowują dotychczasowy focus, a focusy przeanalizowanych krawędzi i odkrytych węzłów następnej warstwy są wyznaczone bez normalizacji

#### Scenario: Limit osiągnięty na granicy warstwy

- **WHEN** limit wyczerpuje się dokładnie po przeanalizowaniu ostatniego węzła warstwy
- **THEN** odkryta następna warstwa pozostaje w grafie trawersowania z wyznaczonym focusem, ale nie jest analizowana

### Requirement: Focus krawędzi

Focus krawędzi wychodzącej od analizowanego węzła do następnej lub tej samej warstwy MUST wynosić `(focus węzła * waga krawędzi * (1 - focusDecay)) / (liczba rozpatrywanych krawędzi ^ focusDivisionFactor)`. `focusDivisionFactor` MUST należeć do `[0, 1]` i domyślnie MUST wynosić 1. Krawędź same-layer MUST mieć pojedynczy wkład wybranego deterministycznie końca.

#### Scenario: Wzór focusu krawędzi

- **WHEN** węzeł ma `N` rozpatrywanych krawędzi wychodzących
- **THEN** focus każdej z nich wynosi iloczyn focusu węzła, wagi krawędzi i `1 - focusDecay`, podzielony przez `N ^ focusDivisionFactor`

#### Scenario: Współczynnik podziału równy zero

- **WHEN** `focusDivisionFactor` wynosi 0
- **THEN** czynnik podziału wynosi 1 i focus krawędzi nie jest dzielony przez liczbę krawędzi

#### Scenario: Współczynnik podziału równy jeden

- **WHEN** `focusDivisionFactor` wynosi 1
- **THEN** czynnik podziału jest równy liczbie rozpatrywanych krawędzi

#### Scenario: Krawędź same-layer

- **WHEN** krawędź łączy dwa węzły tej samej warstwy
- **THEN** jej focus jest liczony jako pojedynczy wkład końca wybranego deterministycznie, a nie jako suma wkładów obu końców

#### Scenario: Wybór końca krawędzi same-layer

- **WHEN** krawędź same-layer jest rozpatrywana z obu końców
- **THEN** wkład pochodzi od końca o mniejszym identyfikatorze w porządku deterministycznym

#### Scenario: Niepoprawny współczynnik podziału

- **WHEN** `focusDivisionFactor` jest mniejszy od 0 lub większy od 1
- **THEN** trawersowanie kończy się wyjątkiem `IllegalArgumentException`

### Requirement: Focus węzłów następnej warstwy

Focus węzła następnej warstwy MUST być iloczynem wagi węzła i sumy focusów krawędzi warstwy incydentnych z tym węzłem. Focus ten MUST NOT być normalizowany.

#### Scenario: Węzeł z wieloma krawędziami

- **WHEN** węzeł następnej warstwy jest końcem kilku krawędzi warstwy
- **THEN** jego focus jest sumą focusów tych krawędzi przemnożoną przez wagę węzła

#### Scenario: Brak normalizacji węzła

- **WHEN** focus węzła został wyznaczony
- **THEN** nie jest skalowany do sumy focusów warstwy ani do żadnej innej wartości

### Requirement: Brak normalizacji focusu

Trawersowanie MUST NOT normalizować focusów do sumy focusów warstwy. Po zakończeniu trawersowania i przycinania MUST NOT wykonywać globalnej normalizacji focusów. Focusy elementów MUST pozostać wartościami wyznaczonymi przez wzory focusu, z wyjątkiem elementów usuniętych.

#### Scenario: Brak normalizacji warstwowej

- **WHEN** warstwa jest przetwarzana
- **THEN** focusy jej krawędzi i węzłów nie są skalowane do sumy focusów warstwy

#### Scenario: Brak normalizacji globalnej

- **WHEN** trawersowanie i przycinanie się kończą
- **THEN** focusy węzłów i krawędzi wyniku nie są skalowane do globalnej sumy

#### Scenario: Brak korekty po cutoffach

- **WHEN** elementy zostaną usunięte przez `layerCutOff` lub `focusCutOff`
- **THEN** focusy pozostałych elementów nie są przeliczane ani renormalizowane

### Requirement: Próg layerCutOff dla węzłów

Węzły następnej warstwy z focusem mniejszym niż `layerCutOff` MUST zostać wyeliminowane wraz z incydentnymi krawędziami. Focusy pozostałych węzłów MUST NOT być korygowane.

#### Scenario: Eliminacja słabych węzłów

- **WHEN** część węzłów warstwy ma focus poniżej `layerCutOff`
- **THEN** węzły te nie trafiają do grafu trawersowania, a focusy pozostałych węzłów pozostają niezmienione

#### Scenario: Pusta warstwa

- **WHEN** wszystkie węzły warstwy mają focus poniżej `layerCutOff`
- **THEN** warstwa jest pusta i trawersowanie się kończy

### Requirement: Próg layerCutOff dla krawędzi

Krawędzie warstwy prowadzące do wyeliminowanych węzłów MUST zostać wyeliminowane. Krawędzie z focusem mniejszym niż `layerCutOff` MUST zostać wyeliminowane, z wyjątkiem sytuacji, gdy ich usunięcie pozbawiłoby któryś pozostawiony węzeł następnej warstwy połączenia z warstwą poprzednią. Focusy pozostałych krawędzi MUST NOT być korygowane.

#### Scenario: Krawędź zbędna

- **WHEN** krawędź ma focus poniżej `layerCutOff`, a jej węzeł docelowy ma inne połączenie z warstwą poprzednią
- **THEN** krawędź zostaje wyeliminowana, a focusy pozostałych krawędzi pozostają niezmienione

#### Scenario: Krawędź będąca jedynym połączeniem

- **WHEN** krawędź ma focus poniżej `layerCutOff`, ale jest jedynym połączeniem pozostawionego węzła z warstwą poprzednią
- **THEN** krawędź zostaje zachowana mimo progu

#### Scenario: Wszystkie krawędzie węzła poniżej progu

- **WHEN** wszystkie krawędzie łączące pozostawiony węzeł z warstwą poprzednią mają focus poniżej `layerCutOff`
- **THEN** co najmniej jedna z nich zostaje zachowana

### Requirement: Zakończenie trawersowania

Trawersowanie MUST zakończyć się, gdy wyznaczona następna warstwa nie zawiera żadnego węzła albo gdy osiągnięto limit `maxAnalyzedNodes`. Grafy warstw i krawędzi wyznaczone do tego momentu tworzą graf trawersowania.

#### Scenario: Ostatnia warstwa

- **WHEN** kolejna warstwa byłaby pusta
- **THEN** proces trawersowania kończy się, a dotychczasowe warstwy tworzą graf trawersowania

#### Scenario: Osiągnięty limit analizowanych węzłów

- **WHEN** liczba przeanalizowanych węzłów osiągnęła `maxAnalyzedNodes`
- **THEN** proces trawersowania kończy się, a dotychczasowe warstwy i krawędzie tworzą graf trawersowania

### Requirement: Przycinanie z zachowaniem spójności

Po trawersowaniu MUST nastąpić przycinanie, chyba że `skipPruning` jest włączone: węzły i krawędzie z focusem mniejszym niż `focusCutOff` MUST być usuwane, o ile każdy pozostawiony węzeł pozostaje osiągalny z węzła startowego w kierunku trawersowania. Krawędzie incydentne do usuniętych węzłów MUST być usuwane razem z nimi. Focusy pozostałych elementów MUST NOT być zmieniane.

#### Scenario: Usunięcie niepotrzebnej krawędzi

- **WHEN** krawędź ma focus poniżej `focusCutOff` i nie jest potrzebna do osiągalności żadnego pozostałego węzła
- **THEN** krawędź zostaje usunięta z grafu wynikowego

#### Scenario: Zachowanie mostu

- **WHEN** krawędź ma focus poniżej `focusCutOff`, ale jej usunięcie zerwałoby osiągalność pozostałego węzła
- **THEN** krawędź zostaje zachowana

#### Scenario: Usunięcie węzła

- **WHEN** węzeł ma focus poniżej `focusCutOff`, a jego usunięcie nie zrywa osiągalności pozostałych węzłów
- **THEN** węzeł i jego krawędzie zostają usunięte

#### Scenario: Zachowanie węzła na jedynej ścieżce

- **WHEN** węzeł ma focus poniżej `focusCutOff`, ale jego usunięcie zrywałoby osiągalność innego pozostałego węzła
- **THEN** węzeł zostaje zachowany

#### Scenario: Ponowna ocena sąsiada z tej samej warstwy

- **WHEN** niskofocusowy węzeł `u` był zachowany, bo jego usunięcie zrywałoby połączenie z węzłem `v` z tej samej warstwy, a `v` zostaje później usunięty
- **THEN** `u` jest ponownie rozpatrywany i usuwany, jeśli jego usunięcie nie zrywa spójności

#### Scenario: Ponowna ocena krawędzi

- **WHEN** krawędź była zachowana wyłącznie ze względu na połączenie węzła, który zostaje później usunięty
- **THEN** krawędź jest ponownie rozpatrywana i usuwana, jeśli nie jest już potrzebna do spójności

### Requirement: Opcja skipPruning

Opcja `skipPruning` MUST domyślnie wynosić `false`. Gdy wynosi `true`, etap przycinania MUST zostać pominięty, a graf wynikowy MUST być grafem trawersowania. `focusCutOff` MUST NOT wpływać na wynik w tym trybie.

#### Scenario: Domyślnie przycinanie włączone

- **WHEN** `skipPruning` ma wartość `false`
- **THEN** po trawersowaniu wykonywane jest przycinanie według `focusCutOff`

#### Scenario: Przycinanie wyłączone

- **WHEN** `skipPruning` ma wartość `true`
- **THEN** graf wynikowy zawiera wszystkie elementy grafu trawersowania, a `focusCutOff` jest ignorowany

### Requirement: Struktura grafu wynikowego

Wynik MUST być grafem zawierającym wyłącznie pozostawione węzły i krawędzie. Każdy węzeł MUST przechowywać focus, odwołanie do bazowego węzła i depth; każda krawędź MUST przechowywać focus, odwołanie do bazowej krawędzi i depth. Krawędzie MUST wskazywać węzły wynikowego grafu, a zapytania o krawędzie węzła MUST respektować kierunek.

#### Scenario: Opakowanie danych bazowych

- **WHEN** węzeł lub krawędź trafia do wyniku
- **THEN** przechowuje focus, depth i odwołanie do odpowiedniego elementu bazowego `GraphView`

#### Scenario: Zapytanie o krawędzie węzła

- **WHEN** dla węzła wyniku pytamy o krawędzie w kierunku `FORWARD`, `BACKWARD` lub `BIDIRECT`
- **THEN** zwracane są wyłącznie krawędzie wyniku incydentne z tym węzłem zgodnie z kierunkiem

### Requirement: Opcja addDebugInfo i pole debugInfo

Opcja `addDebugInfo` MUST sterować generowaniem debugInfo. Gdy ma wartość `false`, `FocusGraph.debugInfo` MUST być `None`, a wynik MUST być identyczny jak bez debugInfo. Gdy ma wartość `true`, `FocusGraph.debugInfo` MUST być `Some(DebugInfo)`.

#### Scenario: DebugInfo wyłączone

- **WHEN** `addDebugInfo` ma wartość `false`
- **THEN** `FocusGraph.debugInfo` jest `None`, a wynik nie zależy od mechanizmu debugInfo

#### Scenario: DebugInfo włączone

- **WHEN** `addDebugInfo` ma wartość `true`
- **THEN** `FocusGraph.debugInfo` jest `Some(DebugInfo)` z wypełnionymi statystykami

#### Scenario: Pusty wynik z włączonym debugInfo

- **WHEN** węzeł startowy nie istnieje, a `addDebugInfo` ma wartość `true`
- **THEN** `FocusGraph.debugInfo` jest `Some(DebugInfo)` z zerowymi licznikami i pustymi statystykami

### Requirement: Liczniki debugInfo

`DebugInfo` MUST zawierać `analyzedNodes` i `analyzedEdges`. `analyzedNodes` MUST być liczbą unikalnych węzłów bazowych rozwiniętych w trawersowaniu; węzeł startowy MUST się liczyć. `analyzedEdges` MUST być liczbą unikalnych krawędzi bazowych sprawdzonych podczas analizy węzłów. Liczniki MUST respektować `maxAnalyzedNodes`.

#### Scenario: Liczniki analizy

- **WHEN** trawersowanie analizuje węzły i ich krawędzie
- **THEN** `analyzedNodes` i `analyzedEdges` zawierają liczby unikalnych przeanalizowanych elementów bazowych

#### Scenario: Limit analizowanych węzłów w debugInfo

- **WHEN** `maxAnalyzedNodes` ogranicza trawersowanie
- **THEN** `analyzedNodes` nie przekracza limitu, a `analyzedEdges` odzwierciedla krawędzie sprawdzone dla przeanalizowanych węzłów

#### Scenario: Brak analizy

- **WHEN** węzeł startowy nie istnieje
- **THEN** `analyzedNodes` i `analyzedEdges` wynoszą zero

### Requirement: Statystyki wag w debugInfo

`DebugInfo` MUST zawierać sekcje `traversal` i `result`. Każda sekcja MUST zawierać `nodeWeightMin`, `nodeWeightMax`, `nodeWeightAverage`, `nodeWeightVariance`, `edgeWeightMin`, `edgeWeightMax`, `edgeWeightAverage`, `edgeWeightVariance`. Statystyki MUST dotyczyć wag bazowych elementów danego grafu; wariancja MUST być populacyjna; dla zbioru pustego wartości MUST wynosić 0.0.

#### Scenario: Statystyki wag obu grafów

- **WHEN** `addDebugInfo` jest włączone
- **THEN** sekcja `traversal` opisuje wagi grafu trawersowania, a sekcja `result` wagi grafu wynikowego

#### Scenario: Pusty zbiór wag

- **WHEN** dany graf nie zawiera węzłów lub krawędzi
- **THEN** odpowiednie statystyki wag wynoszą 0.0

### Requirement: Liczebność grafów w debugInfo

Każda sekcja `GraphDebugInfo` MUST zawierać `nodeCount` i `edgeCount`. Pola `traversal.nodeCount` i `traversal.edgeCount` MUST opisywać liczbę węzłów i krawędzi grafu trawersowania, a pola sekcji `result` — grafu wynikowego.

#### Scenario: Liczebność grafu trawersowania

- **WHEN** `addDebugInfo` jest włączone
- **THEN** `traversal.nodeCount` i `traversal.edgeCount` są równe liczbie węzłów i krawędzi grafu trawersowania

#### Scenario: Liczebność grafu wynikowego

- **WHEN** `addDebugInfo` jest włączone
- **THEN** `result.nodeCount` i `result.edgeCount` są równe liczbie węzłów i krawędzi grafu wynikowego

#### Scenario: Puste grafy

- **WHEN** dana sekcja opisuje pusty graf
- **THEN** `nodeCount` i `edgeCount` wynoszą zero

### Requirement: Warstwy w debugInfo

`DebugInfo` MUST zawierać `layers` dla sekcji `traversal` i `result`. Każda warstwa MUST zawierać `depth`, `nodeCount`, `edgeCount` oraz sumę, minimum, maksimum, średnią i wariancję focusu węzłów i krawędzi. Warstwy MUST obejmować depths od `0` do maksymalnego depth danego grafu.

#### Scenario: Statystyki warstw

- **WHEN** `addDebugInfo` jest włączone
- **THEN** każda warstwa zawiera liczby węzłów i krawędzi oraz statystyki focusu dla swojej warstwy

#### Scenario: Warstwy grafu trawersowania i wyniku

- **WHEN** przycinanie usuwa elementy grafu trawersowania
- **THEN** sekcja `traversal` opisuje warstwy sprzed przycinania, a sekcja `result` warstwy po przycinaniu

#### Scenario: Brak wpływu normalizacji na warstwy

- **WHEN** opisywane są focusy warstw
- **THEN** są to focusy wyznaczone bezpośrednio przez trawersowanie, bez normalizacji

### Requirement: Nieistniejący węzeł startowy

Jeśli węzeł startowy nie istnieje w bazowym `GraphView`, wynik MUST być pustym grafem bez węzłów i krawędzi.

#### Scenario: Brak węzła startowego

- **WHEN** dla podanego designatora węzeł startowy nie istnieje w bazowym widoku
- **THEN** zwracany graf ma zero węzłów i zero krawędzi
