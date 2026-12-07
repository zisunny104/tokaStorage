# tokaStorage

共用儲存函式庫，**不是插件，不要放入伺服器 `plugins`**。提供 SQLite、JSON、YAML 三種格式，預設 SQLite。

[English](#english)

## API

Maven 座標：`dev.toka:tokaStorage:<版本>`，版本以 `pom.xml` 為準；以下 JAR 檔名中的 `<版本>` 請換成實際建置版本。使用方須將本函式庫與依賴一起打包（含 JDBC driver）。SnakeYAML 可自行 relocate；SQLite 的 native resources、driver class 與 service metadata 必須保留。產物有薄 `output/tokaStorage-<版本>.jar` 與自帶依賴的 `output/tokaStorage-<版本>-all.jar`；後者同時提供離線 CLI，SnakeYAML 已 relocate。

```java
import dev.toka.storage.*;
import com.google.gson.JsonObject;
import java.nio.file.Path;

try (DocumentStore store = DocumentStore.open(new StoreConfig(Path.of("data/storage"), 1))) {
    JsonObject state = new JsonObject();
    state.addProperty("world", "HePingZhiDi");
    store.save("state", state);
    JsonObject saved = store.load("state").orElseThrow();
}
```

`StoreConfig(Backend, Path, int schemaVersion)` 明確指定格式；`StoreConfig(Path,int)` 預設 SQLite。`load` 回傳 `Optional<JsonObject>`，另有 `save`、`saveAll`、`delete`、`keys`、`snapshot` 與 `close`，I/O 失敗以 `IOException` 回報。資料 key 限 `[A-Za-z0-9][A-Za-z0-9._-]{0,127}`，沒有任意路徑讀寫。回傳及儲存資料皆與呼叫方的 JsonObject 分離。

每個儲存目錄只能由一個本函式庫 instance 開啟，使用 OS file lock。backend 不同但已有其他格式的儲存檔時會拒絕開啟，不能單純改設定得到空資料庫。呼叫方負責完整關閉，再明確搬遷。schemaVersion 必須相符，不猜測 schema 升級，也不自動匯入插件舊檔。

## 寫入方式與限制

- SQLite：`save` 單筆自動提交，`saveAll` 以同一交易批次寫入。使用 `synchronous FULL` 與 `DELETE journal`。
- JSON／YAML：格式含 `schemaVersion` 與 `documents`，每次修改重寫整份檔案後以 atomic rename 取代；檔案系統不支援時回報失敗。整份上限 16 MiB。
- Windows 上暫時的 `AccessDeniedException` 最多重試四次。
- 大整數與高精度小數保持精確；YAML 安全載入，拒絕重複的 key 與 alias。
- API 為同步呼叫，不要在移動、聊天、方塊事件等頻繁路徑做 I/O。
- 不提供跨儲存庫、跨插件或資料庫與世界資料夾之間的原子交易。
- 斷電耐久性依檔案系統與硬體而定，重要流程仍需自行記錄與復原。
- file lock 只約束使用本函式庫的程序。
- `snapshot` 與搬遷會把全部資料載入記憶體，不適合單筆巨大資料。

## 離線搬遷

```text
java -jar output/tokaStorage-<版本>-all.jar migrate JSON /path/source SQLITE /path/new-target 1 /path/backups
```

來源必須已存在對應 backend 資料檔，目標整個目錄不得存在，也不能置於來源內。搬遷取得來源 lock，先保存獨立 JSON snapshot backup 並比對，再寫入新的 staging 目錄、逐筆比對、關閉並重新開啟驗證，最後移到新目標。數字比對使用精確 BigDecimal 語意，不用 double 近似判斷。

失敗時來源與既有目標保持原狀，備份與暫存目錄保留；暫存目錄內有 `MIGRATION_FAILED.txt` 時不要啟用。備份只含本函式庫的資料，不含世界或其他插件的檔案。

## 隔離的 SQLite driver

使用方插件若提供 META-INF/toka/sqlite-jdbc.jar，使用僅繼承 Java platform 的獨立 classloader，保留 JNI 套件名稱。未提供時沿用該插件的 classloader。需自行設定打包方式才有隔離效果，資料格式不變。

## 依賴

函式庫，不是插件。Gson、SnakeYAML、SQLite JDBC 為 Apache-2.0，SLF4J 為 MIT。

### 必要

| 項目 | 用途 |
| --- | --- |
| SQLite JDBC | SQLite 儲存 |
| Gson | JSON 儲存 |
| SnakeYAML | YAML 儲存 |
| SLF4J | SQLite 驅動的紀錄介面 |

### 選用

無。

Java 版本見 `pom.xml`。建置：`build.ps1`。

## 授權

以 [GNU General Public License v3.0](LICENSE) 授權。

Copyright © zisunny104 與貢獻者。

---

# English

A document storage library with SQLite (default), JSON and YAML backends. It is not a plugin; do not put it in `plugins/`. Shade it with its dependencies.

```java
try (DocumentStore store = DocumentStore.open(new StoreConfig(Path.of("data/storage"), 1))) {
    JsonObject state = new JsonObject();
    state.addProperty("world", "world");
    store.save("state", state);
    JsonObject saved = store.load("state").orElseThrow();
}
```

- Methods: `load`, `save`, `saveAll`, `delete`, `keys`, `snapshot`, `close`; calls are synchronous.
- One instance per directory (file lock). Changing the backend in settings does not migrate data.
- No transactions across stores; JSON and YAML files are limited to 16 MiB.
- Offline migration, with a backup and verification:

```text
java -jar output/tokaStorage-<version>-all.jar migrate JSON /path/source SQLITE /path/new-target 1 /path/backups
```

## Dependencies

**Required:** SQLite JDBC, Gson, SnakeYAML, SLF4J. **Optional:** none.

Java version: see `pom.xml`. Build: `build.ps1`.

## License

[GNU General Public License v3.0](LICENSE). Copyright © zisunny104 and contributors.

[授權沿革與致謝](ACKNOWLEDGMENTS.md)
