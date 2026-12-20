# crawler-station · 云端爬虫 + 下载站

跑在 GitHub Actions 云端的 Linux 爬虫，加上一个安卓「下载站」客户端。手机零负担，云端随便造。

## 组成

| 部分 | 位置 | 说明 |
|---|---|---|
| 云端爬虫 | `crawler/harvest.mjs` | 每天 09:17（北京时间）自动抓开源安卓应用最新 release，生成 `data/station.json` |
| 下载站 App | `app/` | 原生 Kotlin + Compose，启动拉云端数据（失败回落内置），列表 + 一键下载 |
| APK 云构建 | `.github/workflows/build.yml` | push 到 main 自动编 debug APK，Artifacts 下载 `station-apk` |

## 数据流

```
云端爬虫(每日) ──→ data/station.json ──→ App 启动时拉取 ──→ 展示 / 下载
                     ↑
        数据更新不用重编 APK；App 代码变了才触发云构建
```

## 加新源

编辑 `crawler/harvest.mjs` 的 `SOURCES`，塞一行：

```js
{ repo: 'owner/repo', category: '分类', desc: '一句话简介' },
```

只要该仓库 release 里有 `.apk`，第二天就会出现在下载站里。

## 构建产物

- App：Actions 页面最新 `Build APK` run → Artifacts → `station-apk`
- 数据：`data/station.json`（App 运行时直接读 raw.githubusercontent.com）
