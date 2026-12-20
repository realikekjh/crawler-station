// 云端 Linux 爬虫：抓开源安卓应用的最新 release → 生成 data/station.json（下载站数据源）。
// 在 GitHub Actions 里每天自动跑（crawler.yml），也可本地手动：GH_TOKEN=xxx node crawler/harvest.mjs
// 设计原则：单个源失败不影响整体；有 GH_TOKEN 走 5000 次/小时限额，没有也能跑（60 次/小时够用）。
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const DIR = path.dirname(fileURLToPath(import.meta.url))
const OUT = path.join(DIR, '..', 'data', 'station.json')
const TOKEN = process.env.GH_TOKEN || ''
const UA = 'crawler-station-bot'

// 源清单：repo + 分类 + 一句话简介。加源往这里塞一行就行。
const SOURCES = [
  { repo: 'TeamNewPipe/NewPipe', category: '影音', desc: 'YouTube 开源客户端，无广告无追踪' },
  { repo: 'termux/termux-app', category: '工具', desc: 'Android 上的 Linux 终端模拟器' },
  { repo: 'organicmaps/organicmaps', category: '地图', desc: '开源离线地图导航，不依赖 Google' },
  { repo: 'AntennaPod/AntennaPod', category: '影音', desc: '开源播客客户端' },
  { repo: 'syncthing/syncthing-android', category: '工具', desc: '开源点对点文件同步' },
  { repo: 'element-hq/element-android', category: '社交', desc: 'Matrix 开源即时通讯' },
  { repo: 'd4rken-org/sdmaid-se', category: '工具', desc: '系统清理维护工具' },
  { repo: 'microg/GmsCore', category: '工具', desc: '开源 Google 服务替代' },
]

function fmtSize(n) {
  if (!n) return ''
  if (n < 1024 * 1024) return (n / 1024).toFixed(0) + 'KB'
  if (n < 1024 * 1024 * 1024) return (n / 1024 / 1024).toFixed(1) + 'MB'
  return (n / 1024 / 1024 / 1024).toFixed(2) + 'GB'
}

function pickApk(release) {
  const assets = (release.assets || []).filter((a) => /\.apk$/i.test(a.name || ''))
  if (!assets.length) return null
  const score = (a) => {
    const n = a.name.toLowerCase()
    if (/arm64/.test(n)) return 0
    if (/universal|all|fat/.test(n)) return 1
    if (/armeabi|-v7|32/.test(n)) return 2
    return 3
  }
  return assets.slice().sort((a, b) => score(a) - score(b) || (b.size || 0) - (a.size || 0))[0]
}

async function gh(pathname) {
  const headers = { 'User-Agent': UA, Accept: 'application/vnd.github+json' }
  if (TOKEN) headers.Authorization = 'Bearer ' + TOKEN
  const res = await fetch('https://api.github.com' + pathname, { headers })
  if (res.status === 403 || res.status === 429) throw new Error('限流 ' + res.status)
  if (!res.ok) throw new Error('HTTP ' + res.status)
  return res.json()
}

const sleep = (ms) => new Promise((r) => setTimeout(r, ms))

async function main() {
  const items = []
  for (const s of SOURCES) {
    try {
      let rel = await gh(`/repos/${s.repo}/releases/latest`)
      let apk = pickApk(rel)
      if (!apk) {
        // 最新 release 没带 apk：往前翻最近 10 个 release，找最近一个有的
        const list = await gh(`/repos/${s.repo}/releases?per_page=10`)
        for (const r of list || []) {
          const a2 = pickApk(r)
          if (a2) {
            rel = r
            apk = a2
            break
          }
        }
      }
      if (!apk) {
        console.log(`- ${s.repo}: 近期 release 均无 apk，跳过`)
        continue
      }
      items.push({
        name: s.repo.split('/')[1],
        desc: s.desc,
        category: s.category,
        url: rel.html_url || apk.browser_download_url,
        size: fmtSize(apk.size),
        version: rel.tag_name || '',
      })
      console.log(`✓ ${s.repo} @ ${rel.tag_name} (${fmtSize(apk.size)})`)
    } catch (e) {
      console.log(`✗ ${s.repo}: ${e.message}`)
    }
    await sleep(1200)
  }

  if (!items.length) {
    console.error('一个源都没抓到，保留旧数据退出')
    process.exit(1)
  }

  const data = {
    updated: new Date().toISOString().slice(0, 10),
    source: 'crawler-station 云端爬虫 · ' + items.length + ' 个应用',
    items,
  }
  fs.mkdirSync(path.dirname(OUT), { recursive: true })
  fs.writeFileSync(OUT, JSON.stringify(data, null, 1) + '\n')
  console.log(`已写入 ${OUT}（${items.length} 项）`)
}

main().catch((e) => {
  console.error('FATAL:', e.message)
  process.exit(1)
})
