#  Proyecto Integrador: Desarrollo Asistido por Inteligencia Artificial en la Ingeniería de Software

**Autora:** Alejandra Restrepo Henao
**Institución:** Corporación de Estudios Tecnológicos del Norte del Valle (COTECNOVA)
**Programa:** Técnico Profesional en Programación de Aplicaciones Informáticas
**Año:** 2026

---

##  Descripción del Proyecto

Este repositorio contiene los artefactos de software, la documentación metodológica y las evidencias experimentales del proyecto integrador de investigación. El estudio tiene como objetivo principal **analizar comparativamente la calidad del código, la arquitectura y la completitud funcional** de tres asistentes de Inteligencia Artificial Generativa (Claude, ChatGPT y Grok) frente al desarrollo humano tradicional.

Para garantizar la objetividad científica, se tomó como caso práctico la construcción de un **Sistema de Control de Ventas e Inventario para Mipymes**. A cada modelo de IA se le suministró el mismo *Prompt Maestro*, redactado a partir de una Especificación de Requisitos de Software (ERS) estructurada bajo el estándar internacional **IEEE 830-1998**.

---

##  Metodología y Evaluación

El experimento se dividió en cuatro fases principales de auditoría técnica:

1.  **Ingeniería de Prompts:** Diseño de un *prompt* base con requerimientos funcionales (RF-01 a RF-05) y no funcionales (RNF-01 a RNF-04).
2.  **Pruebas de Caja Negra (Funcionales):** Evaluación de la interfaz gráfica y las reglas de negocio mediante 5 casos de prueba (CP-01 a CP-05) para validar transacciones, bloqueos por falta de *stock* y gestión de clientes.
3.  **Pruebas de Caja Blanca (Unitarias):** Análisis de la lógica interna y suites de pruebas generadas por las IAs (JUnit para Java, pytest/unittest para Python).
4.  **Análisis Estático de Calidad:** Medición de métricas objetivas en la nube y locales.
    *   **SonarCloud:** Code smells, fiabilidad, seguridad, deuda técnica y complejidad.
    *   **Herramientas Locales:** Complejidad Ciclomática mediante **Lizard** e Índice de Mantenibilidad con **Radon**.

---

##  Resultados Principales (Hallazgos)

Los datos recolectados demuestran que la IA acelera la etapa de construcción inicial, pero **no sustituye el criterio de un ingeniero de software**:

*   **Claude (Java/Swing):** Obtuvo el mejor desempeño funcional (90% de cumplimiento) y la mejor arquitectura (*Clean Architecture / DDD*). Sin embargo, fue el más lento (29 min 43 s).
*   **ChatGPT (Python/Web):** Rápido (3 min 19 s), pero generó el código más complejo. Registró un total de **189 en Complejidad Ciclomática** en SonarCloud, con una función (`update_product`) que alcanzó un V(G) de **23**, violando el RNF-02.
*   **Grok (Python/FastAPI):** El más rápido (2 min 53 s), pero el más incompleto (40% funcional). No implementó el historial de pedidos ni validaciones estrictas de *stock*.

**Métricas SonarCloud (Globales):** Mantenibilidad **A**, Duplicación **0.0%**, pero Fiabilidad **C** (31 bugs) y Seguridad **C** (1 vulnerabilidad alta).

> **Conclusión:** La generación de código por IA requiere obligatoriamente un proceso de auditoría, refactorización y supervisión humana (*human-in-the-loop*), tal como se estipula en el Marco Ético para la Inteligencia Artificial en Colombia.

---

##  Estructura del Repositorio

```text
📦 Proyecto_Integrador_COTECNOVA
 ┣ 📂 .github/workflows      # Configuración de CI/CD para SonarCloud (GitHub Actions)
 ┣ 📂 01_documentacion       # Informe Final, ERS IEEE 830 y código PlantUML del diagrama de casos de uso
 ┣ 📂 02_proyectos_ia        # Código fuente generado por cada asistente
 ┃ ┣ 📂 01_Claude_Java_Swing
 ┃ ┣ 📂 02_ChatGPT_Python_Web
 ┃ ┗ 📂 03_Grok_Python_FastAPI
 ┣ 📂 03_evidencias          # Capturas de pantalla de SonarCloud, Lizard, Radon y pruebas de ejecución
 ┣ 📜 README.md              # Este archivo
 ┣ 📜 sonar-project.properties # Configuración de análisis estático
 ┗ 📜 .gitignore             # Exclusión de entornos virtuales (venv) y carpetas compiladas (target)

```
# Requisitos de Ejecución
Para replicar el entorno de desarrollo de cada prototipo:

Para Claude (Java): JDK 17 o superior, IDE IntelliJ IDEA o Eclipse.

Para ChatGPT y Grok (Python): Python 3.10+, gestor de paquetes pip. Instalar dependencias con pip install -r requirements.txt.

Análisis de Calidad: Tener instalado SonarScanner o utilizar la integración de GitHub Actions (ya configurada en este repositorio).

# Enlaces de Interés
Repositorio de la Universidad de La Laguna (Antecedente metodológico): Ganuza Izaguirre, 2026

Marco Ético para la IA en Colombia: Presidencia de la República, 2021


