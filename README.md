# AGHM — AdGuard Home Manager (HyperOS 4 / Miuix)

Android-приложение (`infer.aghm`) для управления форком [1nfeRiuM/AdGuardHome](https://github.com/1nfeRiuM/AdGuardHome) с интерфейсом в стиле **HyperOS 4** на базе [compose-miuix-ui/miuix](https://github.com/compose-miuix-ui/miuix).

## Возможности

- **Полная поддержка форка `1nfeRiuM/AdGuardHome` (`per-client-controls`)**:
  - **Политики шифрованного DNS (`dns_policy`)** для каждого клиента по `ClientID` (DoT / DoH / DoQ):
    - Лимиты QPS (`rate` / `burst`)
    - Дневные и месячные квоты UTC (`daily` / `monthly`) с отображением живого прогресса (`dns_policy_usage`: `accepted`, `rejected`, `today`, `this_month`)
    - Мгновенный Kill Switch (`disabled`) и срок действия (`expires`, RFC3339) с быстрыми пресетами
    - Персональные списки разрешённых и заблокированных доменов (`allowed_domains`, `blocked_domains`)
    - Персональные DNS-перезаписи (`rewrites`: `A`, `AAAA`, `CNAME`, `NXDOMAIN`)
    - Генератор 32-символьного hex `ClientID` и копирование адреса Android Private DNS (`<client_id>.<server_name>`)
  - **NXDOMAIN Retry (`nxdomain_retry`)** в настройках DNS (до 64 доменов, 1–2 DoH upstream).
- **Стандартное управление AdGuard Home**:
  - Дашборд со статусом защиты (временная пауза на 1м / 5м / 15м / 1ч / вручную), статистикой, почасовым графиком, топами доменов.
  - Журнал запросов с поиском, фильтрацией, пагинацией и быстрой блокировкой/разрешением домена.
  - Списки фильтров, пользовательские правила, глобальные DNS-перезаписи, контроль доступа.
  - Поддержка нескольких серверов (HTTP/HTTPS, Basic Auth, самоподписанные сертификаты).
- **Дизайн HyperOS 4 (Miuix `0.9.5`)**:
  - Стеклянные панели `GlassTopAppBar`, `GlassNavigationBar`, `GlassFloatingActionButton` с `LayerBackdrop` и прогрессивным размытием (`miuix-glass`, `miuix-blur`).
  - Фирменные переходы `miuix-nav` (`NavTransitions.MiuixDefault`, `NavTransitions.Expansion` + `navTransitionSource`), пружинный `HorizontalPager` (`PagerNavigationSpringSpec`), `overScrollVertical`, `scrollEndHaptic`, сквиркл-формы (`miuix-squircle`) и Monet `Spec2025`.
- **Автообновление**:
  - Проверка новых релизов через GitHub Releases, загрузка APK с индикатором прогресса и установка через `FileProvider`.
  - Автоматическая сборка и публикация релизов по тегу `v*` через GitHub Actions.

## Сборка

```bash
./gradlew :app:assembleDebug
# или релизный APK:
./gradlew :app:assembleRelease
```
