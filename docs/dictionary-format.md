# 词典文件格式（tirafo-dictionary/1）

键盘按这个格式读词典。一个语言一个文件，纯 UTF-8 JSON（不要 BOM），放在：

```
https://raw.githubusercontent.com/Yokitu/TiryWebsite/main/Tirvod/magicfont/<语言>-dictionary.json
```

现有三份：

| 文件 | 语言 | 谁维护 |
| --- | --- | --- |
| `tirafo-dictionary.json` | Tirafo 语 | **你自己写** |
| `en-dictionary.json` | 英语 | 已写好 |
| `zh-dictionary.json` | 中文 | 已写好 |

键盘里「设置 → 词典地址」可以改成别的目录，文件名规则不变：`<语言>-dictionary.json`。

## 顶层字段

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `format` | 建议 | 固定写 `"tirafo-dictionary/1"`，方便以后升级 |
| `language` | 建议 | 和文件名前缀一致：`tirafo` / `en` / `zh` |
| `label` | 否 | 显示用名字，例如 `"Tirafo 语 → 中文"` |
| `version` | 否 | 词库版本号，字符串 |
| `updated` | 否 | `YYYY-MM-DD` |
| `license` | 否 | 例如 `"CC BY 4.0"` |
| `author` | 否 | 作者 |
| `homepage` | 否 | 主页地址 |
| `script` | 否 | `latin` / `han` / `tirafo` 之类，纯标注 |
| `note` | 否 | 一段备注 |
| `entries` | **是** | 词条数组 |

## 词条字段（entries 里的一项）

| 字段 | 必填 | 说明 |
| --- | --- | --- |
| `word` | **是** | 词本身。拼音文字写原形；Tirafo 词请写**映射字符**（真实字符），不要写 U+E0xx 私用区 |
| `reading` | 否 | 读音。中英用拼音/音标，Tirafo 随便用连字符音节 |
| `ipa` | 否 | 同 `reading`，两者写一个就行 |
| `pos` | 否 | 词性标注，`n.` `v.` `adj.` `短语` 之类，自由文本 |
| `senses` | 否 | 释义数组，见下 |
| `meanings` | 否 | `{"zh": "...", "en": "..."}`，老式写法，`senses` 的简化替代 |
| `examples` | 否 | 例句数组 |
| `alias` | 否 | 别名数组，别名也能被搜到（指向同一条释义） |
| `tags` | 否 | 标签数组，`["语法","核心词"]` |
| `freq` | 否 | 排序权重，整数，默认 0。**精确命中 > freq 大 > 词短** |
| `note` | 否 | 备注，显示在释义后面括号里 |

### senses 两种写法

```json
"senses": ["水的意思", "河流"]
```

```json
"senses": [
  {"zh": "水", "en": "water", "note": "名词"},
  {"zh": "河流", "en": "river"}
]
```

- 字符串写法：语言是 `zh` 时归到英文释义，其它语言归到中文释义（方便写小词库）。
- 对象写法：`zh` / `en` / `note` 都可以有、都可以省。
- 多个释义用 `；` 自动连起来显示。

### examples 写法

```json
"examples": [
  {"text": "water is cold", "zh": "水是凉的"}
]
```

## 匹配规则（决定候选怎么出来）

1. 词条和输入都先做归一化：私用区 `U+E0xx` → 对应的真实字符，再统一小写。
   （所以你在私用区模式打、在词典里写真实字符，能对上。）
2. **前缀匹配**：打 `wa` 能出 `water`；也不是全文检索。
3. `reading` 也会进索引，打拼音/音节前缀也能命中。
4. 排序：完全相同的词最前 → `freq` 大的靠前 → 词短的靠前。
5. `alias` 里的词指向同一条释义，但显示时用 `word`。

## 最小可用示例

```json
{
  "format": "tirafo-dictionary/1",
  "language": "tirafo",
  "entries": [
    {"word": "tirafo", "reading": "ti-ra-fo", "pos": "n.", "senses": [{"zh": "提拉福语"}], "freq": 10},
    {"word": "tej", "pos": "part.", "senses": [{"zh": "的（所属助词）"}], "freq": 8}
  ]
}
```

完整字段示例见 `docs/tirafo-dictionary.example.json`。

## 写完怎么检查

```bash
python3 -m json.tool tirafo-dictionary.json > /dev/null && echo OK
```

一条错一个逗号，整个文件就废了，键盘会静默回退到缓存/内置词库。

## 生效时间

- 键盘启动时先读本地缓存（没有就读 App 内置的 `assets/dict/<语言>.json`），界面立刻可用；
- 缓存在 6 小时以上、或本地没有缓存时，会后台拉一次网络版；
- 想立刻拉：设置页「立即刷新词典」。
- 拉取失败不打扰你，继续用旧的。
