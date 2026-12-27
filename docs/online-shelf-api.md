# Online shelf: confirmed source API (fetched 2026-12-07 from https://ar.jic.io/llms.txt)

## JIC Arabic library (ar.jic.io)
- No login, no key, CORS from any origin, cacheable.
- `GET /api` -> self-describing list of every endpoint.
- `GET /api/halls` -> halls with works count and bytes.
  Halls: Quran & Tafsir, Hadith, Fiqh & Usul, Creed & Theology, Sufism & Ethics,
  History & Biography, Literature & Poetry, Modern Arabic, Language & Lexicon,
  Sciences & Miscellany, Wikisource, Bible (Van Dyck), Treebanks.
- `GET /api/browse/<hall>` -> folders/books inside a hall (browse by folder).
- `GET /api/find?q=...` -> books[] with .path (title search).
- `GET /api/book/<path>` -> catalogue record for one book.
- `GET /t/<path>` -> whole text, text/plain, gzip, cached forever.
- `GET /api/text/?path=<path>&offset=0&limit=20000` -> text slice, returns next_offset.
- `GET /api/search?q=...&limit=10&hall=...` -> full-text hits with snippets.
- Book path form: "hall/folder.../title.txt".
- Licence: OpenITI mostly CC BY-NC-SA 4.0; Wikisource CC BY-SA / public domain.
  Must attribute OpenITI, state non-commercial, share alike.
- Sister libraries, same interface: cn, jp, en, la, el, he, ar, fa, sa, pi, ko, de, fr, ru, es, it .jic.io
  (ko and kr serve the same 9 halls / 11,372 works / 0.61 GB.)

## Wikisource (Arabic) - added source
- MediaWiki API, keyless, needs a real User-Agent, CORS with origin=*.
- Search: /w/api.php?action=query&list=search&srsearch=TERM&format=json&origin=*
- Work text: /w/api.php?action=parse&page=TITLE&prop=text&format=json&origin=*
- Licence CC BY-SA 4.0 (+GFDL). ~94,967 content pages.

## Hadith - added source
- fawazahmed0/hadith-api on jsDelivr, Unlicense (public domain), no rate limits, CORS ok, Arabic editions.

## App obligations for any downloaded work
- Store provenance with the file: library, hall/path, licence, source URL, fetch date.
- Show attribution on the book page and wherever the download is listed.
- More screen: clear non-commercial statement about the app.
- Source layer config-driven: shelves defined as data (name, sources, merge flag, order)
  so the NC shelves can be disabled by config without touching UI code.
