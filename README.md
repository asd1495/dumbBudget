# dumbBudget

Aplicación Android (14+) de finanzas personales **Offline-First**, **Privacy-First** y con **IA 100% local**.

## Principios del Proyecto
- **Cero Internet en el núcleo:** Sin permiso `android.permission.INTERNET` en `:app` ni en módulos `:core`, sin telemetría ni SDKs en la nube.
- **Datos cifrados en reposo:** Room + **SQLCipher** (`net.zetetic:sqlcipher-android`) con llave maestra protegida en **Android Keystore System** (`AES/GCM/NoPadding`).
- **IA Local (Zero Cloud):** Clasificación e inferencia local mediante **ONNX Runtime Android** en hilos secundarios (`Dispatchers.Default` / `Dispatchers.IO`).
- **Aritmética Determinística:** Todos los saldos, intereses y estrategias de deuda (Avalancha, Bola de nieve, Urgencia por fecha) se calculan de forma exacta en Kotlin usando centavos (`Long`) y `java.time`.

## Arquitectura Multi-Módulo
- `:app` — Contenedor principal, navegación Material 3, tema dinámico (Android 14+ / AMOLED puro) y grafo raíz de Hilt.
- `:core:model` — Modelos de dominio puros (`Transaction`, `Account`, `Category`, `CreditCard`, `DebtStrategy`).
- `:core:common` — Dispatchers inyectables, utilidades monetarias y de fechas (`java.time`).
- `:core:database` — Room + SQLCipher, proveedor de clave respaldado por Android Keystore, entidades, DAOs y mappers.
- `:core:ai` — Motor de inferencia local ONNX Runtime (`TransactionClassifier`, ciclo de vida `AutoCloseable`).
- `:feature:dashboard` — Resumen financiero principal.
- `:feature:transactions` — Registro y listado de transacciones con sugerencias locales de categoría.
- `:feature:cards` — Gestión de tarjetas de crédito y simulador determinístico de pago de deuda.
- `:feature:analytics` — Reportes y análisis local de gastos.
- `:feature:settings` — Preferencias (tema AMOLED, seguridad, gestión de modelos locales).

## Requisitos de Compilación
- **JDK:** 17, 21 o 25 (compatible con el JBR embebido de Android Studio Rabbit 3 / 2026.2.3)
- **Android SDK:** `compileSdk = 35`, `minSdk = 34` (Android 14+)
- **Gradle:** 9.3.1 (via `./gradlew`) · **AGP:** 9.1.0 · **Kotlin:** 2.3.0

## Comandos Útiles
```bash
# Ejecutar pruebas unitarias
./gradlew testDebugUnitTest :core:model:test

# Ejecutar Android Lint (incluye verificación de salvaguardas)
./gradlew lint
```

Consulta las reglas y guías completas del proyecto en `.gemini/`.
