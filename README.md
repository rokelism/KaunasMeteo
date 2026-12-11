# KaunasMeteo

„KaunasMeteo“ rodo Kauno orų prognozę. Programėlei reikia interneto ryšio ir įrenginio su „Android 8“ arba naujesne versija.

## Kaip peržiūrėti prognozę

1. Jei paskyros dar neturite, pasirinkite **Registruotis**, įveskite el. pašto adresą bei slaptažodį ir sukurkite paskyrą. Jei paskyrą jau turite, pasirinkite **Prisijungti**.
2. Tik prisijungus programėlė iš `meteo.lt` atsisiunčia Kauno prognozę. „OpenStreetMap“ žemėlapyje Kauno žymeklio vieta nustatoma pagal kartu su prognoze gautas koordinates.
3. Viršutinėje juostoje pasirinkite dieną. Žymeklio langelyje matysite tos dienos žemiausią ir aukščiausią prognozuojamą temperatūrą bei oro sąlygas. Uždarytą langelį galite vėl atverti palietę žymeklį.
4. Norėdami gauti naujausią prognozę, paspauskite atnaujinimo mygtuką ekrano viršuje. Baigę naudotis programėle galite atsijungti.

## Kaip paleisti projektą per „Android Studio“

1. Atsisiųskite projektą. „Android Studio“ spauskite **Open** ir pasirinkite aplanką, kuriame yra `settings.gradle.kts`.
2. „Firebase“ konsolėje sukurkite arba atverkite projektą. Pridėkite „Android“ programėlę ir į lauką **Android package name** įrašykite `lt.kaunas.meteo`.
3. Atsisiųskite šiai programėlei skirtą `google-services.json` ir įdėkite jį į projekto `app` aplanką. Failo kelias turi būti `app/google-services.json`.
4. „Firebase“ konsolėje atverkite **Authentication → Sign-in method**, įjunkite **Email/Password** ir išsaugokite pakeitimą.
5. „Android Studio“ paleiskite **Sync Project with Gradle Files**. Kai sinchronizavimas baigsis, pasirinkite emuliatorių arba prijungtą telefoną su įjungtu USB derinimu ir spauskite **Run**.
