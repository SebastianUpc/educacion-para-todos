# Educación para Todos

Plataforma web de apoyo al aprendizaje escolar. Permite a los docentes registrar evaluaciones, seguir el avance de sus estudiantes en un dashboard y generar ejercicios de refuerzo personalizados con inteligencia artificial.

**Curso:** Arquitectura de Aplicaciones Web · UPC · NRC 8254 · Grupo 2

## Aplicación desplegada

| Parte | Enlace |
|---|---|
| Frontend (Angular, Netlify) | https://educacion-para-todos.netlify.app |
| Backend (Spring Boot, Azure App Service) | https://educacion-para-todos-febncwb2h2b5amgu.northcentralus-01.azurewebsites.net |
| Documentación de la API (Swagger) | https://educacion-para-todos-febncwb2h2b5amgu.northcentralus-01.azurewebsites.net/swagger-ui.html |

## Tecnologías

- **Backend:** Java 21, Spring Boot 4, Spring Data JPA, Spring Security con JWT (OAuth2 Resource Server), Bean Validation, ModelMapper, springdoc-openapi.
- **Base de datos:** PostgreSQL.
- **Frontend:** Angular 21, Angular Material, ng2-charts (Chart.js).
- **Despliegue:** GitHub Actions → Azure App Service (backend) y Netlify (frontend).

## Funcionalidades principales

- CRUD de colegios, aulas, roles, usuarios, temas, ejercicios, evaluaciones, progreso y respuestas.
- Inicio y cierre de sesión con JWT, rutas protegidas por rol y pantalla de acceso denegado.
- Reportes gráficos y **dashboard académico** con 6 gráficos: estado de evaluaciones, evaluaciones por mes, estudiantes por aula, avance por tema, estudiantes con más evaluaciones y rendimiento por tema, además de la lista de estudiantes que necesitan refuerzo.
- **Ejercicios personalizados con IA:** el docente elige un estudiante y un tema; la IA tiene en cuenta su progreso y sus errores recientes, y el docente revisa y aprueba los ejercicios antes de guardarlos.

## APIs externas

| # | API | Uso en el sistema | Key |
|---|---|---|---|
| 1 | **Google Gemini** | Genera ejercicios personalizados (pantalla *Ejercicios con IA*) | `GEMINI_API_KEY` |
| 2 | **Groq** | Genera tips académicos que rotan en el home | `GROQ_API_KEY` |
| 3 | **Wikipedia (API REST de Wikimedia)** | Muestra "¿Qué es…?" con el resumen de cada tema | No necesita |

En las tres, **el frontend nunca llama directamente a la API externa ni conoce sus keys**: le pide los datos al backend, y el backend hace la llamada. Las keys se leen solo de variables de entorno. A las APIs externas no se les envían datos personales de los estudiantes (Groq y Wikipedia solo reciben temas generales). Groq y Wikipedia usan caché para no agotar sus límites de uso y tienen un respaldo si no responden.

## Roles y permisos

| Rol | Qué puede hacer |
|---|---|
| **ADMIN** | Todo: gestión de usuarios, roles, colegios, reportes y datos académicos de todos. |
| **DOCENTE** | Gestiona aulas, temas, ejercicios y evaluaciones; ve el dashboard y genera ejercicios con IA **solo para los estudiantes de su aula**. |
| **ESTUDIANTE** | Consulta temas y ejercicios, y **solo sus propias** evaluaciones, progreso y respuestas. |
| **APODERADO** | Consulta, en modo lectura, **solo la información académica de sus hijos**. |

Los permisos se validan en el backend con `@PreAuthorize` (qué rol puede usar cada endpoint) y con `AlcanceAcademicoService` (qué estudiantes puede ver cada usuario). El frontend solo oculta en el menú lo que el perfil no puede usar.

## Estructura del proyecto

```
├── src/main/java/pe/edu/upc/educacionparatodos
│   ├── controllers          # Endpoints REST
│   ├── dtos                 # Objetos que entran y salen de la API
│   ├── entities             # Entidades JPA
│   ├── repositories         # Acceso a datos (Spring Data JPA)
│   ├── servicesinterfaces   # Contratos de los servicios
│   ├── servicesimplements   # Lógica de negocio
│   ├── integrations         # Clientes de Gemini, Groq y Wikipedia
│   ├── security             # JWT, usuarios y configuración de seguridad
│   └── exceptions           # Manejo centralizado de errores
├── src/test                 # Pruebas unitarias
├── frontEducacion           # Aplicación Angular
└── .github/workflows        # Despliegue automático a Azure
```

## Ejecutar en local

**Requisitos:** Java 21, PostgreSQL, Node.js y Angular CLI.

1. Cree una base de datos vacía en PostgreSQL (por ejemplo `educacion_para_todos`).
2. Copie `local.properties.example` como `local.properties` (junto al `pom.xml`) y complete la conexión a la base de datos y, si quiere usar la IA, sus API keys. **Este archivo está en `.gitignore` y nunca se sube al repositorio.**
3. Ejecute el backend: `./mvnw spring-boot:run` (o desde IntelliJ). Queda en `http://localhost:8080`.
4. Ejecute el frontend:
   ```
   cd frontEducacion
   npm install
   ng serve
   ```
   Queda en `http://localhost:4200`.
5. Opcional: para cargar datos de prueba del dashboard, ejecute `datos-prueba.sql` en la base de datos después de arrancar el backend una vez.

### Variables de entorno (producción)

| Variable | Descripción |
|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Conexión a PostgreSQL |
| `JWT_SECRET` | Clave para firmar los tokens (obligatoria en producción) |
| `GEMINI_API_KEY` | API key de Google Gemini |
| `GROQ_API_KEY` | API key de Groq |
| `GEMINI_MODEL`, `GROQ_MODEL` | Opcionales: cambiar el modelo de IA sin tocar el código |

## Pruebas

```
./mvnw test
```

Incluyen la matriz de autorización por rol, el alcance de datos de cada rol, el login, las reglas de usuarios, el dashboard y los clientes de las tres APIs externas.
