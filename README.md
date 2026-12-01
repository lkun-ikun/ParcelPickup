# 取件码 · Android 单机版

一个只给自己用的安卓 App：收到取件短信后**自动解析、自动入库、通知栏提醒**，打开 App 就能看到所有待取件，不需要粘贴、截图或装转发工具。

- **下载页**：[GitHub Releases](https://github.com/lkun-ikun/ParcelPickup/releases/latest)
- **正式包**：[ParcelPickup-release.apk](ParcelPickup-release.apk)（45.4 KB，已混淆 + 已签名，v1.2）
- 调试包：[ParcelPickup-debug.apk](ParcelPickup-debug.apk)（仅开发用）
- 包名：`com.parcel.pickup`
- 系统要求：Android 6.0 及以上
- **不联网、不上传**，没有申请网络权限

![首页](shots/main.png)

## 安装

**方式一：直接装到手机**

把 `ParcelPickup-release.apk` 传到手机（微信文件传输助手 / 数据线 / 网盘都行），点击安装，允许「安装未知来源应用」。

如果手机上装过旧版本且签名不同（比如之前的调试包），先卸载旧版再装，否则会提示“签名不一致”。

**方式二：用 adb**

```powershell
adb install -r ParcelPickup-release.apk
```

## 第一次打开

会弹两个权限，都要允许：

- **接收短信**：自动识别取件码的核心权限
- **读取短信**：首次启动时扫描收件箱里已有的取件短信

如果误点了拒绝，首页会出现橙色提示条，点它重新授权；也可以到系统设置 → 应用 → 取件码 → 权限里打开。

## 它是怎么做到“零操作”的

```
取件短信到达
  → 系统把短信广播发给 App（App 不用打开）
  → App 解析出驿站 / 取件码 / 货架
  → 存进手机本地数据库
  → 通知栏弹出「取件码 · 菜鸟驿站」
  → 打开 App 就能看到
```

短信广播是系统级事件，App 在后台甚至被杀掉也能被拉起（除非你手动“强行停止”）。

### 打开 App 时会补扫吗？

会。每次冷启动都会补扫一次，回到前台也会检查：

- 冷启动必扫，热启动 1 分钟内不重复扫，避免频繁读收件箱
- 只查上次扫描之后的新短信，并往前多查 1 天，防止短信延迟到达
- 手动「重新扫描短信」是全量扫描
- 数据库按「取件码 + 驿站 + 到达时间 ±12 小时」去重，已取/已过期的记录不会被重扫复活

这样即使 App 被强行停止、权限刚打开、或者广播漏收，打开 App 也能把取件码补回来。

## 功能

- **自动识别**：菜鸟驿站、丰巢、京东、顺丰、中通、圆通、韵达、申通、邮政、极兔等常见取件短信
- **通知提醒**：新包裹到达时通知栏直接显示取件码
- **列表管理**：全部 / 待取 / 已取 / 已过期；过期自动归档
- **快捷操作**：点卡片或「复制」复制取件码；「✓ 标记已取」；长按卡片可复制 / 标记 / 删除
- **复制全部**：顶部「复制待取码」一次复制所有待取件
- **手动添加**：右下角「+」，粘贴短信自动识别，或直接填
- **历史导入**：右上角菜单 →「重新扫描短信」，把收件箱里已有的取件短信补进来
- **过期时间**：能识别「21:00 前」「3月5日」；识别不到就默认 24 小时

![已取状态](shots/taken.png)

![手动添加](shots/add.png)

## 华为 / EMUI 设置建议

为了不漏短信，建议在手机管家或系统设置里给「取件码」：

- 允许**自启动**
- 允许**后台活动**
- 电池优化设为**不限制**

另外：**不要**在最近任务里把 App 强行停止，否则收不到广播，直到你再次打开它。

## 隐私

- 没有 `INTERNET` 权限，数据不会离开手机
- 只保存解析出来的驿站、取件码、位置、时间，不保存短信原文
- 收件箱扫描只挑含「取件码/取货码/提货码」或「驿站/快递柜/丰巢」的短信，其他短信不读、不存
- 卸载 App 会删除全部数据

## 验证情况

- 模拟器真实短信链路：发送菜鸟驿站短信 → 收到广播 → 解析出 `8-2-3041` → 通知栏弹出 → 列表出现卡片
- 手机上已安装 **release 1.2**，启动、解析、通知、标记已取均正常
- 自动补扫：强制停止 App → 发一条丰巢短信 → 打开 App，短信被扫描补入
- 去重：把补入的记录标记已取后再手动全量重扫，不会复活、不会重复

![真实短信测试](shots/sms-test.png)

在你手机上也可以用「右上角菜单 → 模拟一条取件短信」快速验证解析和通知；验证完记得「清空所有数据」。

## Release 包与“加密”

这个包做了三层处理：

| 处理 | 说明 |
|---|---|
| **代码混淆** | R8 full mode：类/方法/字段重命名、优化、无用代码裁剪，非组件类统一挪到默认包 |
| **资源裁剪** | `shrinkResources` 移除未使用资源，资源文件名也被压缩（如 `res/Q4.xml`） |
| **签名** | RSA 2048 位，APK Signature Scheme v1 + v2，`debuggable=false`，无调试信息 |

这不是“加壳”式的 DEX 加密。真加固（360加固、腾讯乐固、梆梆等）需要把 APK 上传到第三方平台，通常要账号/付费，而且壳和短信广播、权限申请可能有兼容问题，个人自用不建议。

**签名文件（务必备份）**

- Keystore：`keystore/parcel-release.jks`
- 密码配置：`keystore.properties`
- 证书 SHA-256：`24D8C7FEC204316117333A01345A5870D779C53FE66CB30E354EABD66BFD8754`
- APK SHA-256：`8C601EF638198B45343EEE1D21B980371D885271C966660B197616ED52B931A0`

> GitHub 仓库里**没有**上传 `keystore/` 和 `keystore.properties`（签名私钥不能公开），它们只在本机保留。

丢了 keystore 或密码，就无法给已安装的版本做覆盖升级，只能卸载重装。建议把 `keystore/` 和 `keystore.properties` 一起备份到网盘/密码管理器。

## 自己构建

需要 JDK 11、Android SDK（compileSdk 32、build-tools 32.0.0）。

```powershell
cd E:\AI\deepseek\parcel-app
.\gradlew.bat assembleRelease
```

产物：`app\build\outputs\apk\release\app-release.apk`

也可以直接用 Android Studio 打开 `parcel-app` 目录。

### 代码结构

```
parcel-app/
├─ app/src/main/
│  ├─ java/com/parcel/pickup/
│  │  ├─ MainActivity.java      列表、筛选、菜单、权限
│  │  ├─ AddActivity.java       手动添加 / 粘贴识别
│  │  ├─ SmsReceiver.java       系统短信广播接收器
│  │  ├─ SmsProcessor.java      解析入库、通知、收件箱扫描
│  │  ├─ Parser.java            短信解析规则
│  │  ├─ Parcel.java            数据模型与状态
│  │  ├─ ParcelDb.java          SQLite 存储
│  │  ├─ ParcelAdapter.java     列表卡片
│  │  └─ NotificationHelper.java 通知渠道
│  ├─ res/                      布局、颜色、图标
│  └─ AndroidManifest.xml
├─ keystore/parcel-release.jks  发布签名
├─ keystore.properties          签名密码
├─ ParcelPickup-release.apk     正式包
└─ ParcelPickup-debug.apk       调试包
```

## 已知限制

- 只支持安卓；iPhone 拿不到短信权限，做不了这个形态
- 短信必须发到这台手机；双卡都支持
- 少数快递公司的短信格式可能识别不到，可以手动添加
- Android 13 及以上首次通知时会额外弹一次通知权限
- 这是**个人自用**的签名包，不适合直接上架应用商店（Google Play 对短信权限限制很严，国内商店也要隐私合规）
