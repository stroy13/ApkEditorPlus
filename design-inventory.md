# Инвентаризация концепций APK Editor Plus

Аудит всех сохранённых изображений и конкретных расхождений: [design-audit.md](design-audit.md).

Рабочий реестр, а не утверждение, что проверены абсолютно все ветви приложения. Последняя сверка — по исходникам текущей ветки и индексам `design/`, `design-next/`, `design-next-2/`. Концепции иллюстративны: их кнопки, подписи и данные не обязательно соответствуют реализации. Перед изменением интерфейса сверять с кодом и сохранять функции. Системные экраны Android контролируются системой.

**Статусы:** «сохранено» — выбранный PNG находится в Git; «выбрано, файл утрачен» — пользователь выбирал изображение, но оно не было отправлено в Git и исчезло при обновлении среды; «общая концепция» — тема показана, но конкретный дочерний диалог или состояние не подтверждены. Не предлагать сохранённую или уже выбранную концепцию повторно как новую; восстановление утраченных вариантов — отдельный вопрос.

## Основные разделы и экраны

| Реальная область / источник | Статус и выбранные файлы |
|---|---|
| Главная, меню, тёмная тема — `MainActivity` | Сохранено: `design/launcher-home.png`, `home-menu.png`, `home-dark-theme.png`. |
| Файлы APK, установленные приложения, проекты — `FileListActivity`, `UserAppActivity`, `ProjectListActivity`, `EditModeDialog` | Сохранено: `design/open-apk-file.png`, `installed-apps.png`, `saved-projects.png`, `edit-mode.png`, `empty-projects.png`, `project-removal.png`. |
| Проект, строки, файлы, манифест — `ApkInfoActivity`, `AxmlEditActivity` | Сохранено: `design/project-strings-concept.png`, `project-files-concept.png`, `project-manifest-concept.png`, `project-more-menu.png`, `project-tools-menu.png`, `project-dark-theme.png`, `project-information.png`. |
| Файловые действия, папки, замена, выбор и поиск | Сохранено: `design/file-actions.png`, `file-multiselect.png`, `file-details.png`, `file-replacement.png`, `rename-file.png`, `create-folder.png`, `sort-files.png`, `search-results.png`; `design-next/add-file.png`, `filename-search-results.png`, `no-results-files.png`, `replacement-confirm.png`; `design-next-2/search-progress.png`. |
| Строки, перевод, языки и сравнение — `ApkInfoActivity` | Сохранено: `design/string-edit.png`, `language-list.png`, `add-language.png`, `translation-method.png`, `translation-source.png`, `translation-target.png`, `translation-scope.png`, `translation-progress.png`, `translation-review.png`, `translation-comparison.png`; `design-next/string-context-menu.png`, `add-translation-key.png`, `mlkit-source.png`, `string-search-empty.png`; `design-next-2/translation-same-language.png`, `resource-comparison-choose.png`, `local-translation-review-edit.png`. Фактические переходы и применимость концепций к различным движкам требуют проверки. |
| Редакторы обычных и больших файлов — `TextEditNormalActivity`, `TextEditBigActivity`, `EditorActivity` | Сохранено: `design/text-editor.png`, `editor-menu.png`, `editor-search.png`, `editor-settings.png`, `unsaved-changes.png`, `xml-line-edit.png`; `design-next/big-file-editor.png`, `editor-lines-operation.png`, `line-jump.png`, `file-too-large.png`, `smali-examples.png`. |
| Сборка и результат — `ApkComposeActivity`, `ApkInfoActivity` | Сохранено: `design/build-confirm.png`, `build-progress.png`, `build-result.png`, `build-error.png`, `build-log.png`; `design-next/rebuild-details.png`. |
| Контрольные точки и диагностика — `ApkInfoActivity` | Сохранено: `design/checkpoint-menu.png`, `restore-checkpoint.png`, `diagnostics-report.png`, `resource-usage.png`; `design-next/restore-checkpoint-files.png`, `backup-permission-error.png`. Конкретные подтверждения и ошибки — общая концепция, не отдельные согласованные изображения. |
| Сравнение и просмотр — `ComparisonActivity`, `ApkInspectionActivity`, `ViewZipImageActivity` | Сохранено: `design/comparison.png`, `binary-diff.png`, `diff-viewer.png`, `apk-inspection.png`, `preview-image.png`; `design-next/signature-report.png`. |
| Редакторы и просмотр данных — `PngEditActivity`, `ColorXmlActivity`, `PrefOverallActivity`, `PrefDetailActivity`, `Sqlite*Activity` | Сохранено: `design/png-editor.png`, `color-picker.png`, `color-resource.png`, `app-data.png`, `preferences-values.png`, `sqlite-browser.png`, `sqlite-table.png`; `design-next/sqlite-record.png`, `add-key-value.png`. Важно: исходный `design/png-editor.png` иллюстрирует несуществующие инструменты рисования (кисть и др.), не считать их функциями. Фактические режимы размера и удаления фона выбраны отдельно: `design-next-2/png-resize-mode.png`, `png-background-removal-mode.png`, `png-transparency-mode.png`; масштаб просмотра — `png-scale-menu.png`, фон просмотра — `png-preview-background.png`, ввод размеров — `png-size-input.png`. Исправленная концепция основного режима и справка: `design-next-3/png-main-actual.png`, `png-help.png`. Дополнительные меню PNG-редактора требуют проверки. |
| Веб-сервер и браузерный редактор — `httpServer/` | Сохранено: `design/web-server.png`, `web-editor.png`, `web-files.png`; `design-next/web-login.png`, `web-diagnostics.png`; `design-next-2/permission-notifications.png`. LAN-доступ и ручное открытие браузера сохраняются. |
| Прочее — `CommonEditActivity`, `OdexPatchActivity`, `HelpActivity` | Сохранено: `design/common-edit.png`, `odex-patcher.png`, `help.png`, `about-app.png`; `design-next/license-dialog.png`, `patch-dialog.png`, `sd-card-storage.png`, `handled-error-log.png`. Справка текстового редактора доступна через `MoreEditorOptionAdapter` и `TextEditBase`; макет не выбран. `DonateActivity` объявлен в манифесте и имеет обработчик в `MainActivity`, но `MenuListAdapter` выводит только ID 0 и 4 — ID 1 (пожертвования) через текущее боковое меню недостижим. Не считать его доступным пунктом меню и не проектировать как активный экран без дополнительной проверки маршрутов. |

## Настройки: все пункты из `apkEditor/src/main/res/xml/settings.xml`

| Ключ / фактический пункт | Статус концепции |
|---|---|
| `MyIcon` | Сохранено: `design-next/icon-picker.png`. |
| `FullScreen` | Выбрано, файл утрачен: `full-screen-setting.png`; общий вид — `design/settings.png`. |
| `AppTheme`, `Language` | Сохранено: `design/theme-picker.png`, `setting-language.png`; перечень тем на картинке неполный и неточный. |
| `AppListOrder` | Сохранено: `design-next/app-order.png`, но на нём есть лишняя сортировка по пакету; позднейший повтор `app-order-actual.png` выбран, файл утрачен. Не предлагать сортировку заново как новый экран. |
| `DecodeMode` | Сохранено: `design/decode-mode.png`, но в нём неверный перечень вариантов; позднейший повтор `decoding-modes-actual.png` выбран, файл утрачен. |
| `SmaliDecoderVersion`, `SmaliEncoderVersion` | Выбрано, файл утрачен: `smali-version.png`. Декодер и кодировщик — отдельные настройки; нельзя считать их одним связанным переключателем. |
| `DecodeDirectory` | Общая концепция настроек `design/settings.png`; конкретный диалог и возможные состояния проверить по `DecodeDirectoryPreference`. |
| `CompressionLevel` | Выбрано, файл утрачен: `zip-compression.png`. |
| `LabZipEngine` | Выбрано, файл утрачен: `zip-engine.png`. |
| `ToolManager` | Сохранено: `design/tool-manager.png`. Вложенные выборы и условия доступны через `ToolManagerActivity` и требуют отдельной проверки. |
| `AaptVersion` | Сохранено: `design-next-2/aapt-picker.png`. |
| `JadxVersion` | Выбрано, файл утрачен: `jadx-picker.png`; повторные предложения позже были пропущены. |
| `SignApkWith` | Сохранено: `design/signing-settings.png`, `design-next/signing-key.png`. |
| `SignSchemes` | Выбрано, файл утрачен: `signature-schemes.png`; повторное предложение позже пропущено. Фактически доступны восемь комбинаций, включая v4 и `.idsig` — `apkEditorPlus/src/main/res/values-ru/graft_strings.xml`. |
| `OutputApkName` | Выбрано, файл утрачен: `output-name.png`. |
| `SmaliEditingEnabled`, `RebuildConfirmation` | Общая концепция: `design/settings.png`; подтверждение сборки: `design/build-confirm.png`. Проверить детали переключателей и условные состояния. |
| `BuildLogLanguage` | Выбрано, файл утрачен: `build-log-language.png`. |
| `LocalAiModel` | Сохранено: `design/ai-models.png`, `installed-models.png`, `model-download-confirm.png`, `model-download-progress.png`; `design-next-2/import-model.png`. Выбрано, файл утрачен: `model-unavailable.png`; применимость действий в эскизах проверять по коду. |
| `NotificationSettings`, `CleanGarbage` | Сохранено: `design-next-2/permission-notifications.png`, `design-next/clean-garbage.png`. |
| `FileRenameOption` | Выбрано, файл утрачен: `extract-rename-setting.png`. Речь о переименовании при извлечении, не об обычном переименовании файла. |

Настройки редактора (`editor_setting.xml`): перенос строк, номера строк, размер шрифта, порог большого файла и ввод символов. Общая концепция `design/editor-settings.png`; конкретный диалог порога уже выбран, но файл `big-file-threshold.png` утрачен.

## Подтверждённые кодом кандидаты на проверку без повторов

Это ещё не утверждение о необходимости отдельного изображения: сначала проверить, не охватывает ли конкретное состояние уже выбранный эскиз.

1. `MainActivity.java:396–401`: подтверждение «Убрать из недавних файлов?» — удаляет запись из истории; не путать с удалением проекта или исходного файла. Сохранено: `design-next-2/recent-remove.png`.
2. `ToolManagerActivity.java:282–378`: выбор ресурсного framework, предупреждение о стороннем источнике, отдельное подтверждение загрузки и отдельное подтверждение применения после установки; проверки SHA-256. Общий экран инструментов уже выбран; подтверждение загрузки сохранено: `design-next-2/framework-download-confirm.png`. Выбор framework сохранён: `design-next-2/framework-picker.png`; остальные состояния отдельно не подтверждены.
3. `ToolManagerActivity.java:262–280`: выбор способа копирования `mycp/cp`, доступность ARM32 и подтверждение стороннего инструмента. Не путать с выбором AAPT. Сохранено: `design-next-2/copy-tool-picker.png`, `mycp-third-party-confirm.png`.
4. `ToolManagerActivity.java:175–185`: информационный диалог «Источники и ограничения». Общий экран инструментов уже выбран. Сохранено: `design-next-2/tool-sources.png`.
5. `ApkInfoActivity.java:1705, 1889`: предупреждение о диагностике во время записи smali и ошибка незавершённой проверки. Учитывать уже выбранную общую концепцию ошибок.

## Дальнейшая сверка

Проследить обработчики действий и зависимые диалоги по всем экранам, в том числе редкие ошибки, доступность функций по версии Android, размеру файла и состоянию проекта; сопоставлять с файлами выше. Изображения из папок `design/` и `design-next/` исключены из рабочей копии через sparse-checkout, но сохранены в Git. Не добавлять новые макеты по одному только совпадению названия: сначала проверять содержание выбранной концепции и реальное поведение кода.

## Проверка достижимости

Недостаточно найти Activity, обработчик или строку: перед предложением нужно проверить фактический список пунктов адаптера, обработчик и условие доступности в текущей сборке. Сравнить с уже выбранными концепциями. Макет пожертвования был ошибочно предложен по существующему, но недостижимому через боковое меню обработчику; пользователь его не выбрал, изображение не сохранялось.
