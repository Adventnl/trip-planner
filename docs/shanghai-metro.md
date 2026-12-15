# Shanghai Metro data

Day Atlas uses Amap's documented [JS API 2.0 transit example and contract](https://lbs.amap.com/demo/javascript-api-v2/example/bus-search/bus-custom) and [walking plugin](https://lbs.amap.com/api/maps-javascript-api/reference/route/walking). The optional Kotlin `ShanghaiMetroDataProvider` interface leaves station metadata and fare lookup separable.

## Operator endpoint observations

Read-only requests from the development environment on 2026-12-15. Sample inputs come from the [unofficial historical request collection](https://github.com/cnmetro/shmetro-api/blob/master/shmetro-api.postman_collection.json). Results below describe the HTTPS samples.

| Host and endpoint | Method and historical inputs | Observed response |
| --- | --- | --- |
| `service.shmetro.com/i/p` | GET with `o=0926&d=0737&t=0`. The collection describes origin and destination station IDs plus ticket type, with `0` for transport card and `1` for single trip. | HTTP 200, JSON fare field `data.p` served as HTML. Fare accuracy was not verified. |
| `service.shmetro.com/i/c` | GET with `o=0926&d=0737&t=0`. The collection also describes `t=MONTOTHUR_0&tm=82740`, with `tm` in seconds since midnight. | HTTP 200. Both samples returned byte-identical route JSON served as HTML, so the historical time mode remains unverified. |
| `m.shmetro.com/core/shmetro/mdstationinfoback.ashx` | POST form `act=slsddl&ln=10&sc=`. The collection uses `ln` for line number. | HTTP 200, HTML station options served as plain text. |
| `m.shmetro.com/interface/metromap/metromap.aspx?func=lines` | POST with an empty body. | HTTP 200, JSON line numbers and colors. |
| Same handler, `func=fltime` | POST with `line=1` in the query, or GET with `stat_id=118`. | HTTP 200, JSON station and direction records with first and last times. |
| Same handler, `func=exfltime` | POST with `line1=1` in the query. | HTTP 200, JSON records with station and direction fields. Timetable accuracy and applicability were not independently verified. |
| `service.shmetro.com/i/sm` | GET with `method=doGetYxqkDetail`. | HTTP 200 with an empty body. |

The [operator website](https://www.shmetro.com/) offers passenger-facing routes, fares and timetables. The [city's December 2026 fare announcement](https://english.shanghai.gov.cn/en-Latest-WhatsNew/20261124/4aca2228b08a463c8dd110794cb5fb0d.html) directs passengers to the official Metro Daduhui fare inquiry. No supported developer contract or reuse terms for these endpoints were found. The app uses none of them at runtime. A future integration needs documented permission, station identifiers, and freshness guarantees from the data provider. Live departures and first/last train lookup are outside the current Amap integration.
