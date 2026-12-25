# 导入
基于java jdk11  
特殊网络环境下使用镜像源

# 基于

https://github.com/FongMi/CatVodSpider  
https://github.com/Greatwallcorner/CatVodSpider

## 爬虫来源
https://github.com/bizhangjie/CatVodSpider
https://github.com/lushunming/AndroidCatVodSpider
https://github.com/mymine/CatVodSpider

# 声明

专用于LumenTV Compose项目, 无法包含安卓相关包，所以在改动中移除了相关代码

欢迎PR

## 替换

1. TextUtils.join方法被替换为StringUtils.join, 后者的分隔符在最后
2. init方法的Context参数被去除

# AI Skill：catvod-spider

项目内置了一份供 AI 使用的 skill，位于 `skills/catvod-spider/`，用于分析目标站点并编写、注册、测试 CatVod Spider。

## 目录结构

```
skills/catvod-spider/
├── SKILL.md                  # 主流程：项目约束、站点分析、编码、注册、测试、自检
└── references/
    ├── contract.md           # Spider 接口契约、返回 JSON 结构、常用工具、config 字段
    ├── templates.md          # HTML / JSON API / 网盘 / 测试类代码模板
    └── anti-debug.md         # Playwright 动态分析、反 F12 / 反调试、接口签名定位
```

## 使用方式

### 方式一：当前项目内直接引用（无需安装）

在对话中明确引用 `SKILL.md`，例如：

> 读取 `skills/catvod-spider/SKILL.md`，按该 skill 分析 `https://example.com` 并新增爬虫 `csp_Example`，写测试并注册到 `json/config.json`。

AI 会先读取 `SKILL.md`，再按需加载 `references/` 下的文档并执行。

### 方式二：安装为全局 skill（之后自动加载）

将整个 `skills/catvod-spider` 目录复制到 SCNet 的全局 skill 目录：

```
C:\Users\Administrator\.sclaw\agent\skills\catvod-spider\
```

保持 `SKILL.md` 在根目录、`references/` 在子目录。新开会话后，`catvod-spider` 会出现在可用 skill 列表中，可直接说：

- “用 catvod-spider 分析某站点并编写 spider”
- “按 catvod-spider 修复 `csp_Xxx` 的搜索失效问题”
- “这个站有 F12 屏蔽和接口签名，用 catvod-spider 的 anti-debug 流程分析”

## 适用场景

- 新增/适配影视站、JSON API 站、网盘分享类站点爬虫
- 修复已失效的 `csp_*` 爬虫
- 站点使用 JS 渲染、屏蔽 F12/右键、`debugger` 死循环、devtools 检测或接口签名/加密时，用 Playwright 抓包定位真实接口
- 编写 JUnit 测试、更新 `json/config.json`、构建 `jar/spider.jar`

> 说明：Playwright 仅作为开发期分析工具，不加入 `spider.jar` 运行时依赖；分析时请遵守目标站点条款与相关法律法规。

