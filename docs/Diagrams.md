# Архитектура

```mermaid
flowchart TD
 A[MainActivity] --> B[Page / Browse / Stats]
 B --> C[CinemaVM]
 C --> D[Repository]
 E[EditorActivity] --> D
 D --> F[Room / SQLite]
 C --> G[ModelManager]
 G --> H[Encoder / MediaPipe]
 G --> D
 C --> I[DataStore]
 B --> J[Retrofit / TMDB]
 J --> D
 B --> K[Engine]
```

## UML

```mermaid
classDiagram
 CinemaVM --> Repository
 CinemaVM --> ModelManager
 ModelManager --> Encoder
 ModelManager --> Repository
 Repository --> CinemaDb
 CinemaDb --> CinemaDao
 Catalog "1" *-- "*" Entry
 Entry *-- Film
 Entry "1" *-- "0..1" Opinion
 Engine ..> Entry
 Engine ..> Pick
 class Engine {
    +cosine(a,b)
    +profile(history)
    +rank(all,anchor,query)
 }
 class Repository {
    +seed()
    +snapshot()
    +save(f)
    +review(id,r)
    +export(uri)
    +restore(uri)
 }
```

## ER

```mermaid
erDiagram
 movies {
    Long id PK
    String key
    String title
    Int year
    String director
    String tags
    String story
    Int external
    Double score
    String poster
    Int minutes
 }
 movie_translations {
    Long mid PK
    String lang PK
    String title
 }
 genres {
    String name PK
 }
 movie_genres {
    Long mid PK
    String genre PK
 }
 actors {
    String name PK
 }
 movie_actors {
    Long mid PK
    String actor PK
 }
 user_movies {
    Long mid PK
    Boolean favourite
    Boolean pending
 }
 watch_entries {
    Long mid PK
    Long stamp PK
 }
 reviews {
    Long mid PK
    Double stars
    String parts
    String body
    Boolean spoiler
 }
 collections {
    String name PK
 }
 collection_movies {
    Long mid PK
    String shelf PK
 }
 movie_embeddings {
    Long mid PK
    String revision
    String fingerprint
    ByteArray bytes
 }
 metadata {
    String name PK
    String value
 }
 movies ||--o{ movie_translations : mid
 movies ||--o{ movie_genres : mid
 genres ||--o{ movie_genres : genre
 movies ||--o{ movie_actors : mid
 actors ||--o{ movie_actors : actor
 movies ||--o| user_movies : mid
 movies ||--o{ watch_entries : mid
 movies ||--o| reviews : mid
 movies ||--o{ collection_movies : mid
 collections ||--o{ collection_movies : shelf
 movies ||--o| movie_embeddings : mid
```
