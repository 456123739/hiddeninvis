# Hidden Invisibility（隐身增强）

Minecraft **1.20.1 / Forge 47.x** 模组：魔改原版「隐身」效果，让它真正「隐身」。

原版隐身只隐藏**身体模型**——盔甲、披风、手持物品、TACZ 枪械、饰品照样显示，药水粒子和跑步尘土还在飘，一受伤也照旧隐身。
本模组把这四件事全部改掉，并且只用一个渲染事件 + 两个极小的 Mixin，几乎零性能开销。

**仓库 / 下载**：<https://github.com/456123739/hiddeninvis> · 成品 jar 见 [Releases](https://github.com/456123739/hiddeninvis/releases/latest)

---

## 功能

| # | 需求 | 实现 |
|---|------|------|
| 1 | 隐身时对**所有其他玩家**隐藏盔甲、披风、手持物品、背部 TACZ 枪械、饰品等全部附加模型 | 直接取消该玩家的整体渲染（身体 / 所有 RenderLayer / 名牌 / 影子），对任何模组添加的渲染层同样生效 |
| 2 | 「光学隐身」：玩家完全隐身，但他所在位置的背景像热空气一样小幅扰动；强度/不透明度由服务端配置 | `renderMode = OPTICAL`，`opticalStrength` / `opticalOpacity` 可调 |
| 3 | 隐身期间受到伤害 → 立即破隐，且不再恢复 | 服务端 `LivingHurtEvent` / `LivingDamageEvent` 移除隐身效果（效果同步到所有客户端，立刻显形）；可选破隐后锁定若干秒禁止再次获得隐身 |
| 4 | 隐身时移动不产生脚步粒子等**所有**粒子，自己的药水粒子也不显示（对全体玩家一致） | 客户端在唯一的粒子入口 `ParticleEngine#createParticle` 处，屏蔽隐形玩家周围半径内的全部粒子 |

`renderMode = VANILLA` 可作为总开关回到原版行为；`FULL` 是「什么都不画」的纯隐身。

### 光学隐身效果预览

测试场景故意用黑白竖条纹背景（最容易看出扰动），第三人称，同一位置同一角度：

| 可见状态 | 光学隐身 |
|---|---|
| ![visible](docs/previews/00-visible-player.png) | ![optical](docs/previews/01-optical-camo.png) |

扰动随时间流动（动图，局部放大）：![animation](docs/previews/03-optical-camo-animation.gif)

再放大一点，能看清条纹在身体轮廓内被扭曲、边缘是渐隐的（没有硬边）：![zoom](docs/previews/02-optical-zoom.png)

默认强度 `opticalStrength = 0.030`，是很明显但不糊的热浪感；想更弱/更强就改这一个值（范围 0–0.08）。

---

## 安装

* **客户端必须安装**（所有视觉效果都在客户端）。
* **服务端可选**：只装客户端也能生效（配置使用内置默认值 + 本地隐身状态判断）；装服务端才能用服务端配置和「受伤破隐」。
* 客户端/服务端都装了时，服务端会在玩家登录时把自己的配置下发到客户端，**渲染效果由服务端说了算**。
* 网络通道是可选的（`displayTest = IGNORE_ALL_VERSION`），原版客户端也能进装了本模组的服务器，反之亦然。

---

## 配置

服务端配置（Forge `SERVER` 类型，随世界保存）：

```
<世界目录>/serverconfig/hiddeninvis-server.toml      # 例如 server/world/serverconfig/... 或 saves/存档名/serverconfig/...
<服务器根目录>/defaultconfigs/hiddeninvis-server.toml  # 可选：给以后新建的世界做默认值
```

```toml
[render]
	renderMode = "OPTICAL"       # VANILLA / FULL / OPTICAL

[optical]
	opticalStrength = 0.030      # 背景位移强度（0～0.08，越大多热浪越明显）
	opticalOpacity = 1.0         # 扰动区域替代身体的程度（0 = 只轻微叠加，1 = 完全替代）
	opticalEdgeSoftness = 14.0   # 轮廓渐隐宽度（像素，2～48）

[particles]
	hideParticles = true         # 是否屏蔽隐形玩家周围的粒子
	particleHideRadius = 1.5     # 屏蔽半径（格，相对玩家碰撞箱外扩）

[damage]
	breakOnDamage = true         # 受伤即破隐
	blockReapplySeconds = 0      # 破隐后多少秒内禁止再次获得隐身（0 = 关闭）
```

改完保存，重进世界/重启服务器生效；控制台执行 `forge config reload` 之类不会重载 SERVER 配置，直接重启最稳。

> `renderMode` / `translucentAlpha` / `hideParticles` / `particleHideRadius` 会在玩家登录和配置重载时由服务端下发给客户端；
> 若服务器没装本模组，客户端使用内置默认值（FULL、0.15、开、1.5）。

---

## 实现要点（便于维护）

* **FULL（完全隐身）**
  `RenderPlayerEvent.Pre` + `RenderLivingEvent.Pre` 取消渲染。
  原版 `LivingEntityRenderer#render` 里「身体 → 所有 RenderLayer → 名牌」都在同一个方法内，取消一次就全部消失；
  盔甲、披风、手持物品、TACZ 枪械、Curios 饰品、鞘翅都是 RenderLayer，因此不需要逐个适配，**也不会有额外的每帧开销**。
  原版影子本身就对隐形实体跳过（`EntityRenderDispatcher` 里 `!entity.isInvisible()` 判定），无需处理。

* **OPTICAL（光学隐身 / 空气扰动折射）**
  效果本质是「不画身体，改画背景的错位采样」，分三步：

  1. **轮廓**：世界渲染到这个隐身玩家时，不画他的模型，而是把顶点（已带姿势、已转到相机相对坐标）
     抄下来并在 CPU 端投到裁剪空间；盔甲/披风/手持物/饰品所在的 RenderLayer 循环照旧跳过。
     帧尾（光影包 final pass 之后、GUI 之前）把这些顶点画成一张**纯白轮廓图**，深度附件直接借用主帧缓冲的
     深度纹理，所以墙、树叶、地形对轮廓的遮挡是硬件做的，不需要拷贝深度。
  2. **柔边**：对轮廓做一次**可分离高斯模糊**（横向一个 pass，纵向在合成时顺带做），半径 =
     `opticalEdgeSoftness` 像素。模糊后的轮廓是**形状感知**的：它跟着头、手臂、腿走，
     而不是在矩形包围盒边缘淡出，因此不会出现「方形渐隐」或「一圈光晕」。
  3. **折射**：合成时用同一张模糊轮廓做遮罩，把整帧拷贝按**非周期流动噪声**错位采样后按遮罩混合。
     遮罩会自然溢出轮廓外若干像素，所以轮廓线彻底消失，是真的「化进背景」。

  噪声是三层不同尺度的 value noise（约 76 / 27 / 11 像素）叠加，随时间向上流动，
  没有正弦周期，因此不会出现「纸板波浪」式的规则边缘；也没有色散、描边或冷色贴片，
  在纯色背景上表现为完全消失而不是一块有色雾。

  **开销**：每帧 1 次整帧 GPU 拷贝 + 3 个小 draw（轮廓、横向模糊、合成），
  模糊与合成都只覆盖玩家屏幕包围盒外扩一点点；没有 CPU 回读、没有额外深度拷贝、没有逐帧分配。

  **为什么放在帧尾**：Iris/Oculus 在世界渲染阶段会关闭外来 shader 的颜色写入，
  而 final pass 之后 `isRenderingWorld=false`，写入恢复，所以同一份代码在有/无光影下都能画。

  离线调参工具在 `tools/offline-camo/`：用真实截图 + 注入的干净底板合成对比图，
  不启动客户端就能一次看多组强度/柔边/噪声组合，避免「一改就开客户端」的低效循环。

* **受伤破隐**：`LivingHurtEvent` + `LivingDamageEvent`（`EventPriority.LOWEST`，被其他模组取消则跳过），`LivingEntity#removeEffect` 会立即同步到客户端。可选 `MobEffectEvent.Applicable` 结果 `DENY` 实现破隐后锁定。

* **粒子**：所有到达客户端的粒子（药水漩涡、跑步尘土、溅水、方块碎屑、模组粒子…）都由 `ParticleEngine#createParticle` 创建，注入一处即可。
  隐形玩家列表每客户端 tick 刷新一次；列表为空（99% 的时间）时每个粒子只多一次 `volatile` 读取 + `isEmpty()`，无需遍历、无内存分配。

* **配置下发**：一个可选 `SimpleChannel`（`hiddeninvis:main`），只有一个 `S2C` 包；用 `isRemotePresent` 保证了不会往没有装模组的客户端发包。

---

## 与「替换玩家模型」类模组的兼容（kinetic / Yes Steve Model 等）

* **可见玩家**：完全不动它们，渲染结果和只装它们时一致。
* **隐身玩家（FULL）**：在 `RenderPlayerEvent.Pre` / `RenderLivingEvent.Pre` 直接取消，
  它们自己也拿不到绘制机会，所以不会漏出模型或配件。
* **隐身玩家（OPTICAL）**：
  * **kinetic**：通过可选适配层（仅当检测到 kinetic 才加载，不写死依赖、不反射它的类）
    接管三处——强制它为本体取 RenderType、把本体顶点送进同一个轮廓捕获器、跳过披风/手持物/头部等 Geo 层。
    它最终仍走 `NativeRenderer → VertexConsumer` 回退写入，所以动画姿势被保留，光学效果与其他玩家一致。
  * **其他接管玩家渲染的模组**：没有可用的捕获入口，直接降级为「完全隐身」，
    绝不会出现「配置了光学隐身却看到一个不透明的人」。

## 与「替换玩家模型」类模组的兼容（kinetic / Yes Steve Model 等）

kinetic、YSM 这类模组（两者架构相同）是这样接管玩家渲染的：监听 `RenderPlayerEvent.Pre`，先用自己的渲染器画
自定义模型，然后 `setCanceled(true)` 让原版 `PlayerRenderer.render` 直接返回。由此有两条**属于它们自身**的结论：

* **原版 `PlayerRenderer` 的一整串 RenderLayer 根本不会执行**——原版盔甲层、披风层，以及别的模组挂在
  原版渲染器上的层（例如 QuickSkin 的披风 `CapeLayer`、TACZ 背枪层、Curios 饰品层）都不会被画。
* kinetic 自己只注册了「手持物品 / 模型披风 / 鞘翅 / 非盔甲头部饰品」这几个层，**没有盔甲层**
  （`CustomPlayerHeadLayer` 里明确跳过 ArmorItem 头盔），所以拿着自定义模型的玩家本来就看不到原版盔甲。

实测证据（`docs/verification/kinetic/`）：把本模组设为 `renderMode = VANILLA`（完全不起作用）后，
kinetic 的模型照常渲染、手持钻石剑可见、**钻石盔甲依旧不显示**；换成 `FULL` 后画面构成完全相同。
也就是说「装了 YSM/kinetic 后盔甲、披风不显示」不是本模组造成的，而是模型替换类模组的接管逻辑。

本模组的兼容处理：

* `RenderPlayerEvent.Pre` / `RenderLivingEvent.Pre` 都用 **`EventPriority.HIGHEST`** 注册，
  隐身判定先于模型模组执行——隐身时先取消，模型模组连自定义模型都不会画出来。
* kinetic/YSM 的渲染器不是 `PlayerRenderer` 子类，本模组拿不到它的绘制入口去调透明度，
  于是 `OPTICAL` 模式下**对这类玩家自动降级为「完全隐身」**（`ClientEventHandler` 里的
  `!(event.getRenderer() instanceof PlayerRenderer)` 分支），绝不会出现「配置成光学隐身，结果画面里是个不透明的人」。
* 可见状态下本模组什么都不做（所有分支都先判隐身），实测 kinetic 模型、手持物渲染与不装本模组时一致。

> 如果希望 kinetic/YSM 的自定义模型上也能显示原版盔甲或 QuickSkin 披风，那需要在模型模组一侧补一个
> 自己的 RenderLayer（YSM 的 `CustomPlayerArmorLayer` 目前只画非盔甲头部物品），不是隐身模组能代劳的。

## 兼容性 / 行为说明

* 与 **TACZ（背部枪械）**、**Curios（饰品）**、披风、鞘翅等一切「玩家附加模型」自动兼容——它们都是 RenderLayer。
* 与队伍「隐身可见」设置、观察者模式保持一致：这些情况走原版逻辑（队友仍能看到半透明队友），本模组不会泄露也不会强行隐藏。
* 只作用于**玩家**；对其他生物（僵尸隐身等）保持原版行为。
* 第一人称下自己的手仍会显示（原版行为）；第三人称下自己也会被隐藏（原版行为一致）。
* 若其他模组自己把玩家模型画在别处（不走 `LivingEntityRenderer`），本模组管不到——正常模组不会这么做。

## 性能

* 渲染：只在隐形玩家渲染时多做 1 次事件判断（取消渲染甚至更省，因为整段绘制被跳过）。
* 粒子：隐形玩家列表为空时每次粒子创建只多 2 次内存读。
* 服务端：受伤事件里一次 `hasEffect` 判断。

## 构建

需要 JDK 17：

```bash
./gradlew build        # 产物：build/libs/hiddeninvis-1.20.1-1.0.0.jar
```

`./gradlew test` 会运行 `MixinTargetTest`：它用 ASM 扫描真实的 Minecraft 字节码，校验三个注入点（`getRenderType` / `renderToBuffer` / `RenderLayer#render`）和粒子入口
`ParticleEngine#createParticle` 的描述符是否仍然存在——换版本时先在这里失败，而不是进游戏才崩。

## 验证记录

`docs/verification/` 里有实际跑客户端（Xvfb + Mesa 软件渲染）截的图，测试场景为：玩家吃隐身药水 + 全身钻石盔甲 + 手持钻石剑 + 每 tick 在身边生成 20 个粒子，第三人称观察。

| 截图 | 场景 | 结果 |
|------|------|------|
| `01-vanilla-baseline.png` | `renderMode = VANILLA` | 原版行为：**漂浮的钻石盔甲 + 剑**（身体不可见） |
| `02-full-mode.png` | `renderMode = FULL` | 全空：盔甲/剑/身体全部消失 |
| `01-optical-camo.png` / `03-optical-camo-animation.gif` | `OPTICAL` | 身体消失，条纹在轮廓内被扭曲并流动，边缘渐隐（见上文预览） |
| `05-particles-visible-filter-off.png` | `hideParticles = false` | 隐形玩家身上一大片粒子 |
| `06-particles-hidden-filter-on.png` | `hideParticles = true` | 同场景完全干净 → 粒子全部被屏蔽 |
| `07-damage-breaks-invisibility.png` | 被 `/damage` 命中后 | 立即显形（盔甲 + 身体可见），之后不再恢复隐身 |

`docs/verification/datapack/` 是复现用的数据包函数（`load/tick/apply`）。

## 许可

MIT，见 `LICENSE`。
