# Проверка сохранённых концепций интерфейса

Проверена версия ветки с 136 выбранными PNG: 86 в `design/`, 29 в `design-next/`, 19 в `design-next-2/`, 2 в `design-next-3/`. Просмотрены все изображения, их наименования сверены между собой; одинаковые файлы дополнительно искались по SHA-256. Для перечисленных ниже критичных расхождений просмотрены реальные ресурсы и обработчики. Это **визуальная инвентаризация, а не доказательство**, что все 136 макетов и все условия приложения полностью проверены: отдельные действия, подменю и тексты ещё требуют детальной сверки. На устройстве проверка не проводилась.

Изображения — иллюстрации и не являются работающим приложением. Нельзя превращать в функциональные требования все надписи и кнопки, нарисованные генератором. Ничего из выбранного не удалялось и исходники приложения не менялись.

## Дубли и пересечения

- **Побайтовых дублей нет:** SHA-256 каждого из 136 файлов отличается. Это не означает отсутствия смысловых повторов.
- **Один и тот же раздел манифеста:** [`design/project-manifest-concept.png`](design/project-manifest-concept.png) и [`design/permissions-manifest.png`](design/permissions-manifest.png) — практически один вид `AndroidManifest.xml`; второй не показывает отдельный редактор разрешений. Для реализации следует выбрать единый основной макет, второй сохранить как альтернативу, а не считать отдельным экраном.
- **Редактор PNG:** [`design/png-editor.png`](design/png-editor.png) и [`design-next-3/png-main-actual.png`](design-next-3/png-main-actual.png) изображают один основной экран в разных вариантах. Первый показывает несуществующие рисовальные инструменты и не должен служить спецификацией функций; второй — исправленное направление. Не удалять выбранный ранее файл автоматически.
- **Подпись:** [`design/signing-settings.png`](design/signing-settings.png) и [`design-next/signing-key.png`](design-next/signing-key.png) частично повторяют выбор ключа, но первый ещё изображает выбор схем. Они не идентичны и оба требуют исправления по реальному списку.
- **Результат поиска:** [`design/search-results.png`](design/search-results.png) и [`design-next/filename-search-results.png`](design-next/filename-search-results.png) относятся к поиску по содержимому и по именам соответственно. Это похожие, но разные варианты, не автоматический дубль.
- **Исходный язык перевода:** [`design/translation-source.png`](design/translation-source.png) и [`design-next/mlkit-source.png`](design-next/mlkit-source.png) соответствуют разным шагам: выбор ресурсов проекта и язык исходного текста для ML Kit/Foxlet. Это не дубль; см. `ApkInfoActivity.beginTranslation()` и `selectGoogleSource()`.
- **Темы:** `design/launcher-home.png` / `home-dark-theme.png` и `project-strings-concept.png` / `project-dark-theme.png` — намеренные примеры одной страницы в разных темах, не лишние копии.
- **Веб-редактор:** `design/web-editor.png` и `design/web-files.png` показывают редактор и дерево файлов; оба нужны для разных состояний.

## Подтверждённые проблемы и недостающие пункты в уже сохранённых макетах

| Файлы | Что не так / чего нет | Сверка и действие |
|---|---|---|
| `design/launcher-home.png`, `home-dark-theme.png` | В выбранном дизайне главного экрана не показаны отдельные действия «Патчер ODEX», «Выход», настройки и сведения; перенос пунктов в новое меню не должен сделать их недоступными. | `apkEditorPlus/src/main/res/layout/activity_main.xml`, `MainActivity.java:150–180, 212–290`. Реорганизовать, сохранив пути доступа. |
| `design/home-menu.png` | На картинке пять пунктов, но текущий боковой список содержит только «Проекты» и «Проверка APK». Настройки и сведения сейчас имеют отдельные кнопки на главном экране, справка — отдельное действие. | `MenuListAdapter.java:19–23`, `MainActivity.java:150–180, 238–290`. Не считать все изображённые пункты текущими пунктами бокового меню. |
| `design/edit-mode.png` | Показаны три режима, но отсутствуют отдельное редактирование XML и условное редактирование данных установленного приложения. | `EditModeDialog.java:51–79`, `apkEditorPlus/src/main/res/layout/dlg_editmode.xml`: данные доступны при наличии packageName, XML скрывается на x86. Сохранить условия доступности. |
| `design/project-more-menu.png` и основные экраны проекта | Изображение меню не показывает фактические отдельные элементы веб-сервера, поворота, патча (при условии доступности), а на экранах не видно статуса преобразования DEX→smali и отдельной кнопки сохранения проекта. | `ApkInfoActivity.java:1231–1245, 1607–1628`, `activity_apkinfo.xml`: не обязательно размещать их в одном меню, но сохранить маршруты и состояния. |
| `design/settings.png` | На картинке отсутствует значительная часть настроек: порядок приложений, каталог декодирования, отдельные версии DEX→smali и smali→DEX, сжатие, ZIP, AAPT, JADX, ключ и схемы подписи, имя выходного APK, язык журнала, уведомления, очистка и переименование. | `apkEditor/src/main/res/xml/settings.xml`. Часть может располагаться ниже экрана, но на выбранной иллюстрации не подтверждена. Нужен полный список с прокруткой. |
| `design/decode-mode.png` | Показаны «Стандартный», «Простой», «Частичный», «Для опытных», «Custom» — это не фактический набор. | `apkEditor/src/main/res/values-ru/arrays.xml:91–94`: все файлы, некоторые файлы, спрашивать перед декодированием. Исправленный вариант выбирался, но его файл утрачен. |
| `design-next/app-order.png` | Нарисована дополнительная сортировка по имени пакета, которой нет в настройке. | `arrays.xml:63–66`: только по названию приложения и по времени установки. Повторный уточнённый вариант был выбран, но утрачен. |
| `design/sort-files.png` | Показаны только имя, размер и дата; отсутствует тип и направления сортировки. | `apkEditorPlus/src/main/res/values-ru/graft_strings.xml:9–17`: восемь комбинаций направления для имени, даты, размера и типа. |
| `design/theme-picker.png` | Нарисованы восемь общих названий, в том числе системная тема; не представлен фактический список из 12 тем. | `apkEditor/src/main/res/values-ru/arrays.xml:72–85`. Сохранить реальные темы и их работу, подписи и образцы исправить. |
| `design/signing-settings.png`, `design-next/signing-key.png` | Схемы v1/v2/v3 представлены независимыми переключателями, в изображении нет v4; в выборе ключа не показан ключ, созданный APK Editor. | `graft_strings.xml:27–35`, `arrays.xml:67–71`: восемь конкретных сочетаний схем, включая v4/.idsig; три варианта ключа. Выбор схем был согласован, но PNG утрачен. |
| `design/tool-manager.png` | На изображении показаны неподтверждённые версии JADX 1.4.7 и smali 2.5.2; отсутствуют отдельные framework и mycp. | `ToolManagerActivity.java:73–148`, `graft_strings.xml:19–25`, `smali_tools.xml:7–10`: реальные версии и условия отличаются. `design-next-2/framework-picker.png` и `copy-tool-picker.png` дополняют этот раздел. |
| `design/project-files-concept.png`, `design-next/no-results-files.png`, `design/search-selected.png`, `design/search-results.png` | Поисковые опции показаны переключателями, заливкой или другим условным оформлением вместо согласованных пользователем aA/TXT и состояния только нижней полоской. В части изображений переключатели отсутствуют. | `apkEditorPlus/src/main/res/layout/activity_apkinfo.xml:77–90`, `ApkInfoActivity.java:1291–1305, 1477–1512`. aA — регистр, TXT — содержимое/имена; фон/рамку для активной кнопки не добавлять. Внимание: конкретные изображения поиска в других местах могут изображать другие сценарии. |
| `design/editor-menu.png` | В макете меню отсутствуют реальные цветовая панель, удаление строк, настройки, HTML (для XML/smali), примеры кода, комментирование строк и Java-код (для smali). Видны дополнительные пункты, которых в этом адаптере нет. | `MoreEditorOptionAdapter.java:30–56`, `TextEditBase.java:340–375`: состав зависит от файла. Сохранить условные команды. |
| `design/png-editor.png` | Карандаш, кисть, ластик, заливка, пипетка, отмена/повтор не подтверждены кодом текущего PNG-редактора. | `PngEditor/.../PngEditActivity.java:245–312`. Реальные три инструмента отражены в `design-next-3/png-main-actual.png`; их отдельные режимы — в `design-next-2/png-*.png`. |
| `design/about-app.png` | Иллюстрация показывает ссылки на справку, лицензии и источники; в фактическом диалоге есть сведения о версиях и кнопка Telegram, отдельные ссылки на эти три раздела кодом диалога не подтверждены. | `AboutDialog.java:33–77`. Сохранить реальную информацию и доступную ссылку; не добавлять несуществующие переходы как факт. |
| `design-next/clean-garbage.png` | Надпись про удаление только временных файлов слишком узкая и может ввести в заблуждение. В макете есть предварительное подтверждение, в текущем обработчике оно не показано. | `SettingActivity.java:579–612`: удаляются `decoded`, `temp` и содержимое рабочего каталога кроме `backups` и `.projects`. Не обещать, что затрагиваются только временные файлы; при реализации явно объяснить реальный объём операции. |
| `design-next-2/import-model.png`, `permission-notifications.png` | Изображены промежуточные информационные окна; в существующем коде импорт сразу открывает системный выбор файла, настройка уведомлений сразу открывает настройки Android. | `SettingActivity.java:166–171, 228–253, 392–400`. Это концептуальные предложения, а не уже существующие шаги; системные окна оформляет Android. |
| `design-next-2/translation-same-language.png` | На картинке предлагается «сохранить переведённый файл как Новый APK», что смешивает перевод ресурсов и отдельную сборку APK. | `ApkInfoActivity.java:3615–3634, 3828–3848`: выбор языков и сохранение перевода не являются автоматической сборкой APK. Удалить это обещание из будущей реализации. |
| `design-next-2/resource-comparison-choose.png`, `design/translation-comparison.png` | В сохранённом потоке отсутствует выбор режима «Только замечания» / «Все строки». | `ApkInfoActivity.java:2010–2059`: два выбора языка, затем отдельный выбор режима; результат и редактирование с условиями. |
| `design/web-editor.png`, `design/web-files.png` | В изображениях адрес локального HTTP показан с символом замка. Это может создать ложное впечатление шифрования. | Реальный веб-сервер использует HTTP, личную ссылку с токеном и LAN, а не HTTPS. Не изображать защищённое соединение; не показывать фиктивные свойства браузера. |
| `design/build-progress.png` | Фраза «Не закрывайте приложение во время сборки» не соответствует условию, что сборка может продолжаться после закрытия страницы, в уведомлении. | `apkEditor/src/main/res/values-ru/strings.xml:368–369`, механика `ApkComposeService`. Уточнить реальное поведение, не обещая невозможного. |
| `design-next/license-dialog.png`, `design-next-2/tool-sources.png`, `design-next-2/local-translation-review-edit.png` и ряд других | Есть нечитаемые/искажённые слова, неподтверждённые условия лицензии и технические надписи. Сгенерированный текст нельзя переносить в приложение или принимать за юридический документ. | Брать точные тексты из исходников, лицензий и согласованных переводов; перерисовать текст вручную. |

## Реальные доступные пункты, для которых точной сохранённой концепции пока не подтверждено

Наличие общего экрана настроек или общего диалога ошибки не означает, что конкретный вариант уже согласован. В то же время отсутствие отдельного PNG не означает, что нужен отдельный новый визуальный шаблон.

1. **Папка декодирования:** настройка поля пути, выбор папки и ошибка отсутствия доступа к записи — `DecodeDirectoryPreference.java`; используется из `settings.xml`.
2. **Сжатие 0–9, ZIP-движок, отдельные DEX→smali / smali→DEX, JADX, имя APK, язык журнала, переименование при извлечении, полный экран:** пункты есть в `settings.xml`. Отдельные изображения ранее выбирались, но их файлы утрачены; не считать пользовательский выбор отсутствующим и не предлагать заново как новый без отдельного решения о восстановлении.
3. **Восемь сочетаний схем подписи:** выбранный файл утрачен; общий сохранённый `signing-settings.png` неправильный и неполный. Важны v4 и отдельный `.idsig`.
4. **Сравнение переводов:** шаг «Что показать» — все строки либо замечания; предупреждения о плейсхолдерах и форматировании при правке — `ApkInfoActivity.java:2045–2150`.
5. **Проверка APK:** подтверждение декодирования обоих APK при сравнении с декодированием — `ApkInspectionActivity.java:150–163`.
6. **Справка текстового редактора:** доступна через его меню «Ещё»; макет был предложен, но не выбран. См. `MoreEditorOptionAdapter.java` и `TextEditBase.java`.
7. **Выбор отдельного размера шрифта и порога большого файла:** `editor_setting.xml`. Общая страница есть, PNG порога ранее выбран, но утрачен.
8. **Результат DEX→smali:** прогресс, итог и подробности преобразования в проекте — `ApkInfoActivity.java:1231–1245`, `activity_apkinfo.xml`; на общих изображениях не различимы.
9. **Состояния выбора framework и сторонних бинарников:** отдельно подтвердить недоступность ARM32 на конкретной установке, успешную установку framework и последующий отдельный выбор — `ToolManagerActivity.java:236–378`; отдельные графические варианты не все подтверждены.

Некоторые примеры могут покрываться общими диалогами; необходимость дополнительных картинок нужно оценивать по фактическому различию поведения, а не по числу сообщений об ошибках.

## Утраченные, но уже выбранные варианты

Отдельные ранее не закоммиченные файлы исчезли при обновлении среды. Их нельзя выдавать за невыбранные: `zip-compression.png`, `full-screen-setting.png`, `signature-schemes.png`, `jadx-picker.png`, `smali-version.png`, `zip-engine.png`, `build-log-language.png`, `extract-rename-setting.png`, `app-order-actual.png`, `big-file-threshold.png`, `decoding-modes-actual.png`, `output-name.png`, `model-unavailable.png`. Часть (`app-order-actual`, `decoding-modes-actual`) исправляла неточности существующих макетов. Не восстанавливать их повторной генерацией без понимания, что это будут новые изображения, а не прежние файлы.

## Учёт всех просмотренных файлов

Ниже перечислены все PNG, входившие в проверку. Отсутствие файла в таблице проблем **не означает**, что его действия полностью проверены или текст корректен: при просмотре выявлены как минимум общие ограничения генерации, а исчерпывающая проверка каждой ветки поведения требует дальнейшей трассировки кода.

### `design/` — 86 изображений

- [about-app.png](design/about-app.png) — состав диалога отличается.
- [add-language.png](design/add-language.png) — просмотрено; детальную функциональную сверку продолжить.
- [ai-models.png](design/ai-models.png) — просмотрено; детальную функциональную сверку продолжить.
- [apk-inspection.png](design/apk-inspection.png) — просмотрено; детальную функциональную сверку продолжить.
- [app-data.png](design/app-data.png) — просмотрено; детальную функциональную сверку продолжить.
- [binary-diff.png](design/binary-diff.png) — просмотрено; детальную функциональную сверку продолжить.
- [build-confirm.png](design/build-confirm.png) — просмотрено; детальную функциональную сверку продолжить.
- [build-error.png](design/build-error.png) — просмотрено; детальную функциональную сверку продолжить.
- [build-log.png](design/build-log.png) — просмотрено; детальную функциональную сверку продолжить.
- [build-progress.png](design/build-progress.png) — неверное указание о закрытии приложения.
- [build-result.png](design/build-result.png) — просмотрено; детальную функциональную сверку продолжить.
- [checkpoint-menu.png](design/checkpoint-menu.png) — просмотрено; детальную функциональную сверку продолжить.
- [color-picker.png](design/color-picker.png) — просмотрено; детальную функциональную сверку продолжить.
- [color-resource.png](design/color-resource.png) — просмотрено; детальную функциональную сверку продолжить.
- [common-edit.png](design/common-edit.png) — просмотрено; детальную функциональную сверку продолжить.
- [comparison.png](design/comparison.png) — просмотрено; детальную функциональную сверку продолжить.
- [create-folder.png](design/create-folder.png) — просмотрено; детальную функциональную сверку продолжить.
- [decode-mode.png](design/decode-mode.png) — неверные варианты.
- [delete-confirm.png](design/delete-confirm.png) — просмотрено; детальную функциональную сверку продолжить.
- [diagnostics-report.png](design/diagnostics-report.png) — просмотрено; детальную функциональную сверку продолжить.
- [diff-viewer.png](design/diff-viewer.png) — просмотрено; детальную функциональную сверку продолжить.
- [edit-mode.png](design/edit-mode.png) — отсутствуют условные режимы XML и данных.
- [editor-menu.png](design/editor-menu.png) — неполные и посторонние команды.
- [editor-search.png](design/editor-search.png) — просмотрено; детальную функциональную сверку продолжить.
- [editor-settings.png](design/editor-settings.png) — просмотрено; детальную функциональную сверку продолжить.
- [empty-projects.png](design/empty-projects.png) — просмотрено; детальную функциональную сверку продолжить.
- [extract-resources.png](design/extract-resources.png) — просмотрено; детальную функциональную сверку продолжить.
- [file-actions.png](design/file-actions.png) — просмотрено; детальную функциональную сверку продолжить.
- [file-details.png](design/file-details.png) — просмотрено; детальную функциональную сверку продолжить.
- [file-multiselect.png](design/file-multiselect.png) — просмотрено; детальную функциональную сверку продолжить.
- [file-replacement.png](design/file-replacement.png) — просмотрено; детальную функциональную сверку продолжить.
- [generic-errors.png](design/generic-errors.png) — просмотрено; детальную функциональную сверку продолжить.
- [help.png](design/help.png) — просмотрено; детальную функциональную сверку продолжить.
- [home-dark-theme.png](design/home-dark-theme.png) — отсутствуют действия главного экрана.
- [home-menu.png](design/home-menu.png) — состав меню отличается.
- [installed-apps.png](design/installed-apps.png) — просмотрено; детальную функциональную сверку продолжить.
- [installed-models.png](design/installed-models.png) — просмотрено; детальную функциональную сверку продолжить.
- [language-list.png](design/language-list.png) — просмотрено; детальную функциональную сверку продолжить.
- [launcher-home.png](design/launcher-home.png) — отсутствуют действия главного экрана.
- [model-download-confirm.png](design/model-download-confirm.png) — просмотрено; детальную функциональную сверку продолжить.
- [model-download-progress.png](design/model-download-progress.png) — просмотрено; детальную функциональную сверку продолжить.
- [odex-patcher.png](design/odex-patcher.png) — просмотрено; детальную функциональную сверку продолжить.
- [open-apk-file.png](design/open-apk-file.png) — просмотрено; детальную функциональную сверку продолжить.
- [opening-project.png](design/opening-project.png) — просмотрено; детальную функциональную сверку продолжить.
- [permission-storage.png](design/permission-storage.png) — просмотрено; детальную функциональную сверку продолжить.
- [permissions-manifest.png](design/permissions-manifest.png) — повтор раздела манифеста.
- [png-editor.png](design/png-editor.png) — несуществующие инструменты.
- [preferences-values.png](design/preferences-values.png) — просмотрено; детальную функциональную сверку продолжить.
- [preview-image.png](design/preview-image.png) — просмотрено; детальную функциональную сверку продолжить.
- [project-dark-theme.png](design/project-dark-theme.png) — просмотрено; детальную функциональную сверку продолжить.
- [project-files-concept.png](design/project-files-concept.png) — поисковые переключатели не соответствуют.
- [project-information.png](design/project-information.png) — просмотрено; детальную функциональную сверку продолжить.
- [project-manifest-concept.png](design/project-manifest-concept.png) — повтор раздела манифеста.
- [project-more-menu.png](design/project-more-menu.png) — проверить доступ к реальным отдельным действиям проекта.
- [project-removal.png](design/project-removal.png) — просмотрено; детальную функциональную сверку продолжить.
- [project-save.png](design/project-save.png) — просмотрено; детальную функциональную сверку продолжить.
- [project-strings-concept.png](design/project-strings-concept.png) — просмотрено; детальную функциональную сверку продолжить.
- [project-tools-menu.png](design/project-tools-menu.png) — просмотрено; детальную функциональную сверку продолжить.
- [rename-file.png](design/rename-file.png) — просмотрено; детальную функциональную сверку продолжить.
- [resource-usage.png](design/resource-usage.png) — просмотрено; детальную функциональную сверку продолжить.
- [restore-checkpoint.png](design/restore-checkpoint.png) — просмотрено; детальную функциональную сверку продолжить.
- [saved-projects.png](design/saved-projects.png) — просмотрено; детальную функциональную сверку продолжить.
- [search-results.png](design/search-results.png) — поисковые переключатели требуют сверки.
- [search-selected.png](design/search-selected.png) — поисковые переключатели требуют сверки.
- [setting-language.png](design/setting-language.png) — просмотрено; детальную функциональную сверку продолжить.
- [settings.png](design/settings.png) — неполный список настроек.
- [signing-settings.png](design/signing-settings.png) — неверные схемы.
- [sort-files.png](design/sort-files.png) — неполные варианты сортировки.
- [sqlite-browser.png](design/sqlite-browser.png) — просмотрено; детальную функциональную сверку продолжить.
- [sqlite-table.png](design/sqlite-table.png) — просмотрено; детальную функциональную сверку продолжить.
- [string-edit.png](design/string-edit.png) — просмотрено; детальную функциональную сверку продолжить.
- [text-editor.png](design/text-editor.png) — просмотрено; детальную функциональную сверку продолжить.
- [theme-picker.png](design/theme-picker.png) — неполный и неверный перечень тем.
- [tool-manager.png](design/tool-manager.png) — неверные версии и отсутствующие инструменты.
- [translation-comparison.png](design/translation-comparison.png) — отсутствует следующий выбор режима.
- [translation-method.png](design/translation-method.png) — просмотрено; детальную функциональную сверку продолжить.
- [translation-progress.png](design/translation-progress.png) — просмотрено; детальную функциональную сверку продолжить.
- [translation-review.png](design/translation-review.png) — просмотрено; детальную функциональную сверку продолжить.
- [translation-scope.png](design/translation-scope.png) — просмотрено; детальную функциональную сверку продолжить.
- [translation-source.png](design/translation-source.png) — просмотрено; детальную функциональную сверку продолжить.
- [translation-target.png](design/translation-target.png) — просмотрено; детальную функциональную сверку продолжить.
- [unsaved-changes.png](design/unsaved-changes.png) — просмотрено; детальную функциональную сверку продолжить.
- [web-editor.png](design/web-editor.png) — неверный признак HTTPS.
- [web-files.png](design/web-files.png) — неверный признак HTTPS.
- [web-server.png](design/web-server.png) — просмотрено; детальную функциональную сверку продолжить.
- [xml-line-edit.png](design/xml-line-edit.png) — просмотрено; детальную функциональную сверку продолжить.

### `design-next/` — 29 изображений

- [add-file.png](design-next/add-file.png) — просмотрено; детальную функциональную сверку продолжить.
- [add-key-value.png](design-next/add-key-value.png) — просмотрено; детальную функциональную сверку продолжить.
- [add-translation-key.png](design-next/add-translation-key.png) — просмотрено; детальную функциональную сверку продолжить.
- [app-order.png](design-next/app-order.png) — лишний вариант сортировки.
- [backup-permission-error.png](design-next/backup-permission-error.png) — просмотрено; детальную функциональную сверку продолжить.
- [big-file-editor.png](design-next/big-file-editor.png) — просмотрено; детальную функциональную сверку продолжить.
- [clean-garbage.png](design-next/clean-garbage.png) — неполное описание очистки.
- [editor-lines-operation.png](design-next/editor-lines-operation.png) — просмотрено; детальную функциональную сверку продолжить.
- [file-too-large.png](design-next/file-too-large.png) — просмотрено; детальную функциональную сверку продолжить.
- [filename-search-results.png](design-next/filename-search-results.png) — просмотрено; детальную функциональную сверку продолжить.
- [handled-error-log.png](design-next/handled-error-log.png) — просмотрено; детальную функциональную сверку продолжить.
- [icon-picker.png](design-next/icon-picker.png) — просмотрено; детальную функциональную сверку продолжить.
- [license-dialog.png](design-next/license-dialog.png) — искажённый юридический текст.
- [line-jump.png](design-next/line-jump.png) — просмотрено; детальную функциональную сверку продолжить.
- [mlkit-source.png](design-next/mlkit-source.png) — просмотрено; детальную функциональную сверку продолжить.
- [no-results-files.png](design-next/no-results-files.png) — поисковые переключатели не соответствуют.
- [patch-dialog.png](design-next/patch-dialog.png) — просмотрено; детальную функциональную сверку продолжить.
- [rebuild-details.png](design-next/rebuild-details.png) — просмотрено; детальную функциональную сверку продолжить.
- [replacement-confirm.png](design-next/replacement-confirm.png) — просмотрено; детальную функциональную сверку продолжить.
- [restore-checkpoint-files.png](design-next/restore-checkpoint-files.png) — просмотрено; детальную функциональную сверку продолжить.
- [sd-card-storage.png](design-next/sd-card-storage.png) — просмотрено; детальную функциональную сверку продолжить.
- [signature-report.png](design-next/signature-report.png) — просмотрено; детальную функциональную сверку продолжить.
- [signing-key.png](design-next/signing-key.png) — неполный выбор ключа.
- [smali-examples.png](design-next/smali-examples.png) — просмотрено; детальную функциональную сверку продолжить.
- [sqlite-record.png](design-next/sqlite-record.png) — просмотрено; детальную функциональную сверку продолжить.
- [string-context-menu.png](design-next/string-context-menu.png) — просмотрено; детальную функциональную сверку продолжить.
- [string-search-empty.png](design-next/string-search-empty.png) — просмотрено; детальную функциональную сверку продолжить.
- [web-diagnostics.png](design-next/web-diagnostics.png) — просмотрено; детальную функциональную сверку продолжить.
- [web-login.png](design-next/web-login.png) — просмотрено; детальную функциональную сверку продолжить.

### `design-next-2/` — 19 изображений

- [aapt-picker.png](design-next-2/aapt-picker.png) — просмотрено; детальную функциональную сверку продолжить.
- [copy-tool-picker.png](design-next-2/copy-tool-picker.png) — просмотрено; детальную функциональную сверку продолжить.
- [framework-download-confirm.png](design-next-2/framework-download-confirm.png) — просмотрено; детальную функциональную сверку продолжить.
- [framework-picker.png](design-next-2/framework-picker.png) — просмотрено; детальную функциональную сверку продолжить.
- [import-model.png](design-next-2/import-model.png) — промежуточный диалог в коде не подтверждён.
- [local-translation-review-edit.png](design-next-2/local-translation-review-edit.png) — искажённые подписи.
- [mycp-third-party-confirm.png](design-next-2/mycp-third-party-confirm.png) — просмотрено; детальную функциональную сверку продолжить.
- [permission-notifications.png](design-next-2/permission-notifications.png) — промежуточный диалог в коде не подтверждён.
- [png-background-removal-mode.png](design-next-2/png-background-removal-mode.png) — просмотрено; детальную функциональную сверку продолжить.
- [png-preview-background.png](design-next-2/png-preview-background.png) — просмотрено; детальную функциональную сверку продолжить.
- [png-resize-mode.png](design-next-2/png-resize-mode.png) — просмотрено; детальную функциональную сверку продолжить.
- [png-scale-menu.png](design-next-2/png-scale-menu.png) — просмотрено; детальную функциональную сверку продолжить.
- [png-size-input.png](design-next-2/png-size-input.png) — просмотрено; детальную функциональную сверку продолжить.
- [png-transparency-mode.png](design-next-2/png-transparency-mode.png) — просмотрено; детальную функциональную сверку продолжить.
- [recent-remove.png](design-next-2/recent-remove.png) — просмотрено; детальную функциональную сверку продолжить.
- [resource-comparison-choose.png](design-next-2/resource-comparison-choose.png) — отсутствует следующий выбор режима.
- [search-progress.png](design-next-2/search-progress.png) — просмотрено; детальную функциональную сверку продолжить.
- [tool-sources.png](design-next-2/tool-sources.png) — искажённые подписи.
- [translation-same-language.png](design-next-2/translation-same-language.png) — ложное обещание сборки APK.

### `design-next-3/` — 2 изображений

- [png-help.png](design-next-3/png-help.png) — просмотрено; детальную функциональную сверку продолжить.
- [png-main-actual.png](design-next-3/png-main-actual.png) — исправленная альтернатива PNG-редактора.
