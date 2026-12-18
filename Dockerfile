# =====================================================================
# Nail Appointments - image της εφαρμογής (Spring Boot 4, Java 25)
#
# Δύο στάδια (multi-stage build):
#   1. build : JDK + Maven, χτίζει το jar και το σπάει σε layers
#   2. τρέξιμο: μόνο JRE + τα layers, ως χρήστης χωρίς root
# Στο τελικό image φτάνει ΜΟΝΟ το στάδιο 2.
#
# Χτίσιμο:  docker build -t nail-appointments .
# Μυστικά (DB_URL, DB_USERNAME, DB_PASSWORD, JWT_SECRET) ΔΕΝ μπαίνουν εδώ:
# δίνονται κατά την εκκίνηση (docker run -e ... / compose με .env).
# =====================================================================


# ---------- Στάδιο 1: χτίσιμο του jar ("εργαστήριο") ----------
# JDK (όχι JRE): εδώ γίνεται compile.
FROM eclipse-temurin:25-jdk AS build
WORKDIR /build

# Πρώτα ΜΟΝΟ όσα χρειάζονται για τις βιβλιοθήκες.
# Αλλάζουν σπάνια -> το στρώμα μένει στην cache και οι βιβλιοθήκες
# δεν ξανακατεβαίνουν σε κάθε αλλαγή του κώδικα.
COPY pom.xml ./
COPY mvnw ./
COPY .mvn .mvn
RUN ./mvnw -B dependency:go-offline

# Μετά ο κώδικας, που αλλάζει συχνά.
# -DskipTests: τα tests θέλουν Postgres (δεν υπάρχει εδώ).
# Κανόνας: .\mvnw test 53/53 στο λάπτοπ πριν από κάθε commit.
COPY src src
RUN ./mvnw -B package -DskipTests

# Σταθερό όνομα, ανεξάρτητο από την έκδοση του pom.xml
# (το extract δίνει στο μικρό jar το ίδιο όνομα με το αρχικό).
RUN cp target/*.jar application.jar

# Σπάσιμο του jar σε layers: dependencies / spring-boot-loader /
# snapshot-dependencies / application (ο κώδικάς μου).
# -Djarmode=tools: τρέχει το εργαλείο, ΟΧΙ την εφαρμογή (δεν θέλει βάση).
RUN java -Djarmode=tools -jar application.jar extract --layers --destination extracted


# ---------- Στάδιο 2: τρέξιμο ("μαγαζί") ----------
# Καθαρό image: από το στάδιο 1 περνά μόνο ό,τι αντιγράφεται με --from=build.
FROM eclipse-temurin:25-jre
WORKDIR /application

# Χρήστης χωρίς δικαιώματα root (λογαριασμός υπηρεσίας, χωρίς login).
# Πριν από τα COPY: δεν αλλάζει ποτέ, άρα μένει πάντα στην cache.
RUN groupadd --system app && useradd --system --gid app --no-create-home app

# Τα 4 κουτιά, ένα στρώμα το καθένα, από το σπάνια στο συχνά αλλαγμένο.
# Σε κάθε deploy αλλάζει (και κατεβαίνει) μόνο το τελευταίο.
COPY --from=build /build/extracted/dependencies/ ./
COPY --from=build /build/extracted/spring-boot-loader/ ./
COPY --from=build /build/extracted/snapshot-dependencies/ ./
COPY --from=build /build/extracted/application/ ./

# Από εδώ και πέρα όλα τρέχουν ως app: διαβάζει τα αρχεία, δεν τα αλλάζει.
USER app

# Μόνο τεκμηρίωση: τη θύρα την ανοίγει το -p / το compose.
EXPOSE 8080

# Μορφή [ ... ]: η Java είναι η κύρια διεργασία και παίρνει το σήμα
# "σταμάτα" -> το Spring κλείνει κανονικά (όχι απότομο kill μετά από 10 s).
# Χωρίς profile: παραγωγή (κανένα seed με test1234).
ENTRYPOINT ["java", "-jar", "application.jar"]
