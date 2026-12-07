# China 5A Scenic Areas — open dataset

All **373** National 5A Scenic Areas in China (the country's highest tourism quality tier) as machine-readable CSV and JSON, with Chinese and English names, pinyin, province, city, GPS coordinates and per-record coordinate provenance.

- **373 records** across **31** provinces and regions
- Chinese + English names, pinyin, province, city
- GPS coordinates with a `coordinate_source` field on every row
- Canonical page URL for each area, plus a guide URL for the **113** areas with an in-depth write-up
- Licensed **CC BY-SA 4.0** — free to reuse with attribution

## Get the data

| File | Direct URL |
|---|---|
| CSV | `https://loreroutes.com/data/china-5a-scenic-areas.csv` |
| JSON | `https://loreroutes.com/data/china-5a-scenic-areas.json` |

Both endpoints send `Access-Control-Allow-Origin: *`, so you can fetch them straight from the browser:

```js
const areas = await fetch('https://loreroutes.com/data/china-5a-scenic-areas.json').then(r => r.json());
console.log(areas.length); // 373
```

```python
import pandas as pd
df = pd.read_csv('https://loreroutes.com/data/china-5a-scenic-areas.csv')
print(df.groupby('province_en').size().sort_values(ascending=False).head())
```

Or clone this repo and read `data/` directly.

## Data dictionary

| Column | Type | Description |
|---|---|---|
| `slug` | string | Stable URL-safe identifier, unique across the dataset |
| `name_en` | string | English name |
| `name_zh` | string | Official Chinese name |
| `pinyin` | string | Romanised reading of the Chinese name |
| `province_en` | string | Province, autonomous region or municipality (English) |
| `province_zh` | string | Same, in Chinese |
| `city_zh` | string | Prefecture-level city (Chinese) |
| `grade` | string | Rating tier — always `5A` in this dataset |
| `latitude` | float | WGS 84 latitude of a representative point |
| `longitude` | float | WGS 84 longitude of a representative point |
| `coordinate_source` | enum | Provenance of the coordinate: `wikipedia`, `wikidata`, `openstreetmap`, `manual` |
| `profile_url` | string | Canonical page for this area |
| `guide_url` | string | In-depth guide, empty when none exists yet |

## What "5A" means

5A is the top tier of China's national scenic area quality-rating system, awarded by the Ministry of Culture and Tourism. It assesses visitor services, accessibility, safety, cleanliness, management and the quality of the attraction itself. **A rating is not a statement about current opening hours, ticketing or accessibility** — always check official local information before travelling.

## Sources

The list of 5A areas and their administrative attributes come from ratings published by China's Ministry of Culture and Tourism. Coordinates are compiled from:

| Source | Records | Upstream license |
|---|---|---|
| Chinese Wikipedia | 232 | CC BY-SA 4.0 |
| OpenStreetMap (via Nominatim) | 77 | ODbL 1.0 |
| Wikidata | 62 | CC0 |
| Manual approximation | 2 | — |

## Known limitations

Please read these before using the coordinates for anything consequential.

1. **Coordinates are representative points**, typically a main entrance or a commonly cited centre — **not** scenic-area boundaries. Several 5A areas span tens of kilometres.
2. **Two records are manual approximations**, flagged as `manual` in `coordinate_source`.
3. **Some areas are grouped administratively.** For example Badaling and Mutianyu are listed under one Great Wall designation but sit ~47 km apart; they appear as separate records that may share a single `guide_url`.
4. **Ratings can change.** Areas are occasionally promoted, demoted or renamed. See `updated` below for the snapshot date.
5. Names are transliterated or translated for the English column; there is no single official English name for many areas.

## License and attribution

This dataset is released under [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/).

Because the coordinates draw on Chinese Wikipedia (CC BY-SA), Wikidata (CC0) and OpenStreetMap (ODbL), **any reuse must credit Lore Routes together with those upstream projects and their contributors.** Suggested attribution:

> China 5A Scenic Areas dataset by [Lore Routes](https://loreroutes.com/destinations/5a/), CC BY-SA 4.0.
> Coordinates derived from Chinese Wikipedia, Wikidata and OpenStreetMap contributors.

## How to cite

```
Lore Routes. China's National 5A Scenic Areas: complete list with coordinates.
Updated 2026-08-04. Retrieved from https://loreroutes.com/destinations/5a/
```

BibTeX:

```bibtex
@misc{loreroutes_china5a,
  author       = {{Lore Routes}},
  title        = {China's National 5A Scenic Areas: complete list with coordinates},
  year         = {2026},
  url          = {https://loreroutes.com/destinations/5a/},
  note         = {CC BY-SA 4.0. Coordinates derived from Chinese Wikipedia, Wikidata and OpenStreetMap contributors.}
}
```

## Updates

`data/` mirrors the files published at [loreroutes.com/destinations/5a/](https://loreroutes.com/destinations/5a/) and is refreshed by a scheduled GitHub Action ([`.github/workflows/sync-dataset.yml`](.github/workflows/sync-dataset.yml)), which commits only when the upstream content actually changes.

**Snapshot date:** 2026-08-04 · **Records:** 373 · **With in-depth guide:** 113

## Related

Each area has a profile page with a locator map and GPS coordinates; 113 of them link to a long-form guide covering the history and legends behind the place. Browse them at [loreroutes.com/destinations/5a/](https://loreroutes.com/destinations/5a/).

Corrections are welcome — open an issue with the `slug` and a source for the correct value.
