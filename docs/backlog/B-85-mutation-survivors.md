---
id: B-85
title: "Что не ловят тесты: выжившие мутанты первого прогона kaputt"
status: open
priority: P2
size: M
stage: stabilize-0.40
---

# B-85 — Что не ловят тесты: выжившие мутанты первого прогона kaputt

Мутационное тестирование подключено через конвенцию sborka (youndie/kaputt#5) к 22 модулям без
Compose. Модули с Compose (`kompot-client`, `*-client`, `kompot-ds-material-compose`,
`kompot-preview`, `kompot-studio`, `kompot-playground`) ждут пилота на одном UI-ките: и
компилятор Compose, и kaputt переписывают IR. Наборы `kompot-tck` и `kompot-client-tck` — это
тесты, их не мутируют.

## Прогон

JVM, Mac M1, каждый модуль целиком (`-Pmutation.since=4b825dc642cb6eb9a060e54bf8d69288fbee4904` —
пустое дерево git, иначе строки первого коммита считаются неизменёнными). 236 с на все модули.

| модуль | мутантов | убито | выжило | из них не исполнялось |
|---|---|---|---|---|
| kompot-spec | 1591 | 942 | 649 | 469 |
| form-core | 127 | 88 (+3 по таймауту) | 36 | 16 |
| kompot-standard | 122 | 75 | 47 | 20 |
| form-standard | 82 | 54 | 28 | 12 |
| kompot-forms-standard | 52 | 24 | 28 | 8 |
| experiments-core | 52 | 39 | 13 | 1 |
| kompot-forms | 44 | 30 | 14 | 7 |
| kompot-navigation | 41 | 35 | 6 | 2 |
| kompot-core | 40 | 23 | 17 | 13 |
| kompot-realtime-server | 30 | 18 | 12 | 4 |
| kompot-theme | 30 | 26 | 4 | 1 |
| kompot-swift-interop | 28 | 9 | 19 | 19 |
| kompot-analytics | 23 | 15 | 8 | 7 |
| kompot-ktor | 21 | 12 | 9 | 3 |
| kompot-wizard, wizard-core, kompot-commands, kompot-client-cache, kompot-auth | 41 | 33 | 8 | 2 |
| kompot-images | 5 | 0 | 5 | 5 |

`kompot-realtime-redis` здесь не считается: его тест против настоящего Redis без `REDIS_URL`
пропускается, и 8 мутантов из 10 не исполнялись. У `kompot-realtime` мутировать нечего.

Повтор двух исправлений на изменённых строках:

- `b93c0b9` (отказ сервера на PSUBSCRIBE, #212): 1 мутант, выжил — см. ниже.
- `af3b741` (#83, `kompot-forms`): 3 мутанта, 2 убиты, выжило значение по умолчанию `currencySpaced`.

## Дыры

1. **`isLoading` формы не проверен.** `FormController.kt:73,215`: убрать `activePatchRequests.update { it + 1 }`
   в `performPatch` или заменить `it > 0` на `false` — ни один тест не падает. Индикатор загрузки
   во время патча не наблюдается ни разу.
2. **Что делает патч с полями.** `FormController.kt:241–246`: `changed = true` у обновлённых и
   `changed = false` у очищенных полей можно перевернуть. Повторная валидация других полей
   (`:264–267`) тоже: условие `otherId == skip || !state.changed` можно отрицать.
3. **Шаблон подписки Redis.** `RedisKompotUpdateBus.kt:65`: `"$channelPrefix:*"` заменяется на
   `""`, и `RefusedSubscriptionTest` проходит — он проверяет отказ, но не канал. Без `REDIS_URL`
   против настоящего Redis не проверяется ничего.
4. **Брокер обновлений.** `KompotUpdateBroadcaster.kt:82`: `check(started)` можно удалить;
   `:74` — пустой набор подписчиков можно оставлять в карте, то есть рост карты, о котором говорит
   комментарий, не закреплён тестом.
5. **Совместимость схем.** `SchemaCompatibility.kt:237`: в условии `(now == null || old == null) && name in spoken`
   можно заменить `||` на `&&` и `&&` на `||` — появление и исчезновение варианта, уже названные иерархией,
   не проверены на повторный отчёт. `:280`, `:337`, `:418` — то же в `baseChanges`, `changesIn`, `fieldChanges`.
6. **Не исполнялись вовсе**: `kompot-swift-interop` (19 из 19 выживших), `kompot-images` (5 из 5),
   `kompot-core` `UnknownComponent.kt` и большая часть `kompot-spec` (469). Это код без тестов в
   своём модуле; часть проверяют TCK-наборы, которые kaputt не видит (youndie/kaputt#14).

## Неотличимые

- 347 замен строковых литералов — тексты сообщений и описаний схем;
- `SchemaCompatibility.kt:505–510` (`firstDifference`) — границы отрывка в тексте ошибки.

## Приёмка

- По пункту 1–5 есть тест, который убивает названные мутанты (`./gradlew :<module>:mutationTest
  -Pmutation.targets=jvm` на этих строках);
- для пункта 6 решено, что из этого тестируется в своём модуле.
