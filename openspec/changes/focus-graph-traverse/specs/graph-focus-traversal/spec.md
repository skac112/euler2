# Spec Delta

## Purpose

Warstwowe trawersowanie ważonego widoku grafu, w którym focus rozchodzi się od węzła startowego, a wynikowy graf zawiera wyłącznie elementy istotne według progów focusu i zachowuje spójność połączeń z węzłem startowym.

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

### Requirement: Wstępny focus krawędzi warstwy

Dla każdego węzła warstwy MUST zostać policzony wstępny focus każdej incydentnej krawędzi zgodnej z kierunkiem, z pominięciem krawędzi prowadzących do wcześniejszych warstw, jako iloczyn wagi krawędzi i focusu węzła. Wkłady obu końców krawędzi tej samej warstwy MUST być sumowane.

#### Scenario: Krawędź do następnej warstwy

- **WHEN** krawędź łączy węzeł warstwy `d` z nieprzypisanym węzłem
- **THEN** jej wstępny focus wynosi waga krawędzi razy focus węzła warstwy `d`

#### Scenario: Krawędź do wcześniejszej warstwy

- **WHEN** krawędź łączy węzeł warstwy `d` z węzłem warstwy mniejszej niż `d`
- **THEN** krawędź nie należy do zbioru krawędzi warstwy `d`

### Requirement: Krawędzie w obrębie warstwy

Krawędź łącząca dwa węzły tej samej warstwy MUST zostać włączona do krawędzi tej warstwy, MUST mieć depth równy numerowi tej warstwy i MUST NOT tworzyć nowego węzła ani stanowić połączenia z warstwą poprzednią.

#### Scenario: Cykl w warstwie

- **WHEN** dwa węzły warstwy `d` są połączone krawędzią
- **THEN** krawędź trafia do grafu z depth `d` i focusem zsumowanym z wkładów obu końców

#### Scenario: Wkład jednokierunkowy

- **WHEN** kierunek jest ustawiony na `FORWARD`, a krawędź w warstwie łączy węzły `u` i `v`
- **THEN** do focusu krawędzi wlicza się wyłącznie wkład węzła `u` jako źródła

### Requirement: Wstępny focus węzłów następnej warstwy

Wstępny focus węzła następnej warstwy MUST być iloczynem wagi węzła i sumy wstępnych focusów krawędzi danej warstwy incydentnych z tym węzłem.

#### Scenario: Węzeł z wieloma krawędziami

- **WHEN** węzeł następnej warstwy jest końcem kilku krawędzi warstwy `d`
- **THEN** jego wstępny focus uwzględnia sumę wstępnych focusów tych krawędzi przemnożoną przez wagę węzła

### Requirement: Normalizacja focusu warstwy

Focus przynależny warstwie `d` MUST wynosić 1 dla `d = 0` oraz iloczyn focusu warstwy `d - 1` i `1 - focusDecay` dla `d > 0`. Po normalizacji suma focusów krawędzi warstwy `d` MUST wynosić focus warstwy `d`, a suma focusów węzłów warstwy `d + 1` MUST wynosić focus warstwy `d + 1`.

#### Scenario: Zachowanie sum focusów

- **WHEN** wszystkie wstępne focusy warstwy są dodatnie
- **THEN** znormalizowane focusy krawędzi sumują się do focusu warstwy, a znormalizowane focusy węzłów następnej warstwy sumują się do jej focusu

#### Scenario: Zerowe wagi

- **WHEN** suma wstępnych focusów danego zbioru wynosi zero
- **THEN** elementy tego zbioru otrzymują focus zero i podlegają wyeliminowaniu przez `layerCutOff`

### Requirement: Próg layerCutOff dla węzłów

Węzły następnej warstwy z focusem mniejszym niż `layerCutOff` MUST zostać wyeliminowane, a focusy pozostałych węzłów MUST zostać skorygowane tak, aby ich suma nadal wynosiła focus tej warstwy.

#### Scenario: Eliminacja słabych węzłów

- **WHEN** część węzłów warstwy ma focus poniżej `layerCutOff`
- **THEN** węzły te nie trafiają do grafu trawersowania, a pozostałe mają focus przeskalowany do focusu warstwy

#### Scenario: Pusta warstwa

- **WHEN** wszystkie węzły warstwy mają focus poniżej `layerCutOff`
- **THEN** warstwa jest pusta i trawersowanie się kończy

### Requirement: Próg layerCutOff dla krawędzi

Krawędzie warstwy prowadzące do wyeliminowanych węzłów MUST zostać wyeliminowane. Krawędzie z focusem mniejszym niż `layerCutOff` MUST zostać wyeliminowane, z wyjątkiem sytuacji, gdy ich usunięcie pozbawiłoby któryś pozostawiony węzeł następnej warstwy połączenia z warstwą poprzednią; focusy pozostałych krawędzi MUST zostać skorygowane do focusu warstwy.

#### Scenario: Krawędź zbędna

- **WHEN** krawędź ma focus poniżej `layerCutOff`, a jej węzeł docelowy ma inne połączenie z warstwą poprzednią
- **THEN** krawędź zostaje wyeliminowana, a focusy pozostałych krawędzi warstwy są renormalizowane

#### Scenario: Krawędź będąca jedynym połączeniem

- **WHEN** krawędź ma focus poniżej `layerCutOff`, ale jest jedynym połączeniem pozostawionego węzła z warstwą poprzednią
- **THEN** krawędź zostaje zachowana mimo progu

#### Scenario: Wszystkie krawędzie węzła poniżej progu

- **WHEN** wszystkie krawędzie łączące pozostawiony węzeł z warstwą poprzednią mają focus poniżej `layerCutOff`
- **THEN** co najmniej jedna z nich zostaje zachowana

### Requirement: Zakończenie trawersowania

Trawersowanie MUST zakończyć się w momencie, gdy wyznaczona następna warstwa nie zawiera żadnego węzła. Grafy warstw i krawędzi wyznaczone do tego momentu tworzą graf trawersowania.

#### Scenario: Ostatnia warstwa

- **WHEN** kolejna warstwa byłaby pusta
- **THEN** proces trawersowania kończy się, a dotychczasowe warstwy tworzą graf trawersowania

### Requirement: Przycinanie z zachowaniem spójności

Po trawersowaniu MUST nastąpić przycinanie: węzły i krawędzie z focusem mniejszym niż `focusCutOff` MUST być usuwane, o ile każdy pozostawiony węzeł pozostaje osiągalny z węzła startowego w kierunku trawersowania. Krawędzie incydentne do usuniętych węzłów MUST być usuwane razem z nimi.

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

### Requirement: Globalna renormalizacja focusu

Po przycięciu MUST zostać policzona globalna suma focusu jako suma focusów warstw od 1 do najgłębszej warstwy wyniku, z użyciem mnożenia przez `1 - focusDecay`. Focusy wszystkich węzłów poza węzłem startowym oraz wszystkich krawędzi MUST zostać przemnożone przez iloraz tej sumy i bieżącej sumy ich focusów; focus węzła startowego MUST pozostać równy 1.

#### Scenario: Renormalizacja wyniku

- **WHEN** graf wynikowy zawiera więcej niż jeden węzeł
- **THEN** suma focusów wszystkich węzłów poza startowym i krawędzi jest równa globalnej sumie focusu, a focus startowy pozostaje 1

#### Scenario: Pusty wynik

- **WHEN** po przycięciu wynik nie zawiera żadnego węzła poza startowym ani żadnej krawędzi
- **THEN** renormalizacja nie zmienia focusu węzła startowego

### Requirement: Struktura grafu wynikowego

Wynik MUST być grafem zawierającym wyłącznie pozostawione węzły i krawędzie. Każdy węzeł MUST przechowywać focus, odwołanie do bazowego węzła i depth; każda krawędź MUST przechowywać focus, odwołanie do bazowej krawędzi i depth. Krawędzie MUST wskazywać węzły wynikowego grafu, a zapytania o krawędzie węzła MUST respektować kierunek.

#### Scenario: Opakowanie danych bazowych

- **WHEN** węzeł lub krawędź trafia do wyniku
- **THEN** przechowuje focus, depth i odwołanie do odpowiedniego elementu bazowego `GraphView`

#### Scenario: Zapytanie o krawędzie węzła

- **WHEN** dla węzła wyniku pytamy o krawędzie w kierunku `FORWARD`, `BACKWARD` lub `BIDIRECT`
- **THEN** zwracane są wyłącznie krawędzie wyniku incydentne z tym węzłem zgodnie z kierunkiem

### Requirement: Nieistniejący węzeł startowy

Jeśli węzeł startowy nie istnieje w bazowym `GraphView`, wynik MUST być pustym grafem bez węzłów i krawędzi.

#### Scenario: Brak węzła startowego

- **WHEN** dla podanego designatora węzeł startowy nie istnieje w bazowym widoku
- **THEN** zwracany graf ma zero węzłów i zero krawędzi
