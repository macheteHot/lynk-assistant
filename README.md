# 领克助手 (Lynk Assistant)

吉利 / 领克 Flyme Auto（OneOS）车机的小工具，**只用普通应用权限**做两件事：

1. **进入工程模式** —— 一键拉起 `com.desaysv.engmode`；
2. **把任意应用写进桌面「我的应用」** —— 通用实现，不写死包名。

外加只读的**设备信息**（VIN / 序列号 / 版本）和系统设置入口。

> 适用于用户自己的车机，用于安装自己开发/侧载的应用。本项目与吉利、领克、
> 德赛西威、魅族官方无关。

---

## 功能

| 功能 | 说明 |
| --- | --- |
| ① 进入工程模式 | 多策略：显式组件 → `getLaunchIntentForPackage` → `MAIN/LAUNCHER` 解析，全过程打印结果 |
| ② 扫描工程模式页面 | 遍历 40+ 个已知 Activity，用 `getActivityInfo()` 读出 `exported`，能直接进的给按钮 |
| ③ 桌面应用列表管理 | 列出所有已安装应用，选中即写入桌面「我的应用」；可批量写入；可按 `_id` 单条删除。**助手启动时会自动把自己写进去**（已有记录则跳过） |
| ④ 设备信息 | `Build` + 车机系统属性（VIN、序列号、版本、ADB 开关…），可一键复制 |
| ⑤ 打开系统设置 | 快捷入口 |
| ⑥ 安装 APK | 扫描本机/U 盘 APK 列表，或从文件选择器挑；交给系统安装器完成（用户确认） |
| ⑦ 应用管理 | 卸载、应用详情、启用/禁用尝试、从桌面记录移除、复制 adb 命令 |
| ⑧ 添加桌面组件 | 6 个槽位各选一个应用，桌面「添加卡片」里有「卡片N（大）」和「卡片N（小）」，卡片只显示该应用图标、点击直接打开。**槽位 1 固定为 lynkPlay**（大卡是横向 LYNK&CO banner，小卡是方形图标，图标打包在 APK 里，开机不闪） |

**写入后需要重启车机生效**，应用会弹窗提示。车机可以用硬件按键强制重启
（不同车型组合不同，常见为长按电源键或音量键组合）。

---

## 安装 / 卸载 / 禁用能做到什么程度

对着本车机的 `framework-res.apk` 实测的权限级别：

| 权限 | protectionLevel | 结果 |
| --- | --- | --- |
| `REQUEST_DELETE_PACKAGES` | `0x00` normal | ✅ 可用 |
| `REQUEST_INSTALL_PACKAGES` | `0x42` signature\|appop | ⚠️ 走系统安装器 + 用户开关可用 |
| `INSTALL_PACKAGES`（静默装） | `0x12` signature\|privileged | ❌ 拿不到 |
| `DELETE_PACKAGES`（静默卸） | `0x12` signature\|privileged | ❌ 拿不到 |
| `CHANGE_COMPONENT_ENABLED_STATE`（禁用） | `0x12` signature\|privileged | ❌ 拿不到 |

所以：

- **安装**：把 APK 复制到应用私有目录，用自带的最小 `ContentProvider` 以
  `content://` 交给系统安装器（Android 7+ 禁止 `file://` 跨进程，而 FileProvider
  在 androidx 里，本项目不依赖 androidx）。没有「安装未知应用」开关时会先跳到系统设置。
  静默安装做不到。
- **卸载**：`ACTION_DELETE` + `package:`，由系统弹出确认界面，不需要特权。
- **禁用**：普通应用**做不到**。代码里保留了调用路径（万一以系统签名构建就能用），
  被拒时会弹出说明并把可直接执行的 adb 命令复制到剪贴板：
  `adb shell pm disable-user --user 0 <包名>`。
- **近似「隐藏」**：功能③的「从桌面记录移除」可以把这个应用从桌面「我的应用」里拿掉
  （只删车机商店记录，不卸载应用）。

---

## 原理

### 进入工程模式

工程模式宿主 `com.desaysv.engmode` 的 `MainActivity` 声明为
`android:exported="true"` 且带 `MAIN/LAUNCHER`，所以任何普通应用都能拉起：

```java
startActivity(new Intent().setComponent(new ComponentName(
        "com.desaysv.engmode", "com.desaysv.engmode.MainActivity"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
```

内部页面（版本信息、屏幕测试、煲机…）大多 `exported=false`，普通应用无法直达，
只能从工程模式菜单进入 —— 功能②会现场告诉你哪些可以。

### 写入桌面应用列表

车机桌面（`com.android.launcher3`）的「我的应用」是白名单驱动的：

```
显示 = 已安装 ∩ (assets 白名单 ∪ 商店 provider 记录 ∪ shortcut)
```

assets 白名单在系统分区只读，所以只能走可写的商店 provider。对着
`OneOS-AppStore.apk` 逆向后确认：

```
permission com.geely.appstore.APPSTORE_PROVIDER   protectionLevel = normal  ← 声明即授予
provider   authorities="com.geely.appstore.AppstoreProvider"  exported=true
table      t_app_info(_id, package_name, apk_name, apk_icon, apk_size,
                      apk_version_name, apk_version_code, apk_type,
                      apk_type_name, display_screen)
insert()   ContentValues 直接进 SQLiteDatabase.insert —— 不校验包名、除 _id 外全部可选
delete()   /appInfo 走 delete(table, null, null) —— 无 _id 会清空整表
```

因此本工具**不写死包名**：权限是 normal 级，对所有包名一视同仁。实现细节：

- `apk_icon` 故意不写（TEXT 列），桌面回落到已安装应用的图标；
- 分类名含「游戏」时桌面归为 `itemType=3`，其余 `itemType=2`；
- 删除只走 `content://…/appInfo/<_id>`，**绝不触发清空整表**；
- 顺带只读查一下桌面的 `com.android.launcher3.interactive/shortcutEntity` 做交叉校验。

---

## 2025 款领克 03 首次进入工程模式

> 首次安装 / 使用前需要先在车机上打开 ADB 开关。

1. 车机进入 **【车辆设置】→【版本和序列号】**，连续点击 **「上 8 下 2」** 进入工程模式。
2. 在工程模式中找到 **【USB2.0 认证】→【DEVICE】→【客制化】**，确认 **ADB 开关已打开**。

---

## 安装

**这台车机的 adbd 会过滤命令里的 `install` 字样**（吉利/领克防篡改），而且不支持流式安装，
所以 `adb install` 会失败（`error: closed`）。用仓库里的脚本，它内部已经拆分了关键字：

```sh
./install-apk.sh                  # 用 ./lynk-assistant.apk，默认 -r -t
./install-apk.sh -b               # 先构建再安装
./install-apk.sh -g lynk-assistant.apk
./install-apk.sh -u <包名>        # 卸载（同样拆分 un+install）
./install-apk.sh -s <序列号> ...  # 多台设备时指定
./install-apk.sh --list           # 列出设备
./install-apk.sh -h               # 全部选项
```

等价的手动两步（脚本就是这么做的）：

```sh
adb push lynk-assistant.apk /data/local/tmp/
adb shell 'a=in; b=stall; pm ${a}${b} -r -t /data/local/tmp/lynk-assistant.apk'
```

也可以把 APK 拷到 U 盘或 `Download` 目录，用应用里的 **⑥ 安装 APK** 装（同样走系统安装器）。

装好后桌面「我的应用」默认**看不到**它（白名单驱动），但**助手每次启动都会自动
把自己写进去**（已有记录则跳过，结果打印在主界面日志里），重启车机后即可在桌面看到
「领克助手」。也可以在应用内用功能③手动增删其它应用。

## 构建

不需要 Gradle、不需要联网，只用 Android SDK build-tools + 一个 JDK：

```sh
ANDROID_HOME=/path/to/Android/sdk ./build.sh
```

可选环境变量：`BT_VERSION`（默认 `36.0.0`）、`PLATFORM`（默认 `android-37.0`）、
`LYNK_KEYSTORE`（默认 `~/.android/debug.keystore`，不存在会自动用 `keytool` 生成）。

重新生成图标（需要 Pillow）：

```sh
python3 make_icons.py
```

目录结构：

```
AndroidManifest.xml
build.sh
install-apk.sh          车机安装/卸载脚本（拆分 install 关键字绕过 adbd 过滤）
make_icons.py
res/values/strings.xml
res/mipmap-*/ic_launcher.png
java/com/geely/lynkassistant/
    MainActivity.java        入口 + 工程模式 + 页面扫描
    AppListActivity.java     桌面应用列表管理（含重启提示）
    AppStoreBridge.java      商店 provider 读写封装
    DeviceInfoActivity.java  设备信息（只读）
    ApkInstallActivity.java  APK 扫描 / 选择 / 安装
    ApkFileProvider.java     最小 ContentProvider（把 APK 交给系统安装器）
    AppManagerActivity.java  卸载 / 禁用尝试 / 应用详情 / 桌面记录移除
    WidgetCardActivity.java  添加桌面组件（6 个槽位选应用，槽位 1 固定）
    CardStore.java           槽位 → 目标应用（槽位 1 恒为 com.shihab.diplay）
    BaseCardWidget.java      桌面卡片基类（画图标 + 点击拉起 + 重绘）
    CardWidget1..6.java      大卡 provider（500×110dp），各占「添加卡片」一项
    CardWidgetSmall1..6.java 小卡 provider（245×110dp），与大卡共用槽位内容
    BootReceiver.java        开机后补画卡片（非固定槽位的图标不持久化）
    res/drawable-nodpi/card_lynkplay.png       固定卡的横向 banner（DiPlay 的 ic_carplay_launcher.png）
    res/drawable-nodpi/card_lynkplay_small.png 固定卡的方形图标（DiPlay 的 ic_carplay.png）
    res/layout/card_fixed*.xml                 固定卡的卡面（initialLayout = 最终画面）
    Ui.java                  深色 UI 组件（分栏 / 返回键 / 卡片）
```

## 桌面卡片（⑧）

给 6 个槽位各选一个应用，桌面长按 → **添加卡片** 里会出现 12 项：

| 名称 | 声明尺寸 | provider | 实测渲染 |
| --- | --- | --- | --- |
| 卡片1（大）…卡片6（大） | 500×110dp | `CardWidget1..6` | 504×240 px |
| 卡片1（小）…卡片6（小） | 245×110dp | `CardWidgetSmall1..6` | 240×240 px（方） |

同一槽位的大卡和小卡**共用目标应用**（都读 `CardStore` 的同一份记录），可以同时摆，
也可以只摆其中一个。`resizeMode="none"`，尺寸在添加时就固定。

### 这张车机桌面的真实尺寸规则

用 `uiautomator dump` 量过：底部是固定高度的横向 `RecyclerView`，每个 item 内容
恒为 **240px 高**，`minHeight` 被忽略，只有 `minWidth` 生效（160dpi 下 dp≈px）：

- 500dp → 504×240（横向长卡）
- 245dp → 240×240（方形卡）
- `minHeight=240dp`（曾经做的 4×2“大卡”）实测仍然是 240px 高，和 4×1 一模一样，
  所以最终只保留 **大 / 小** 两档。

### 槽位 1：固定为 lynkPlay（不闪）

槽位 1 不走 `SharedPreferences`，目标恒为 `com.shihab.diplay`，界面上显示
**「lynkPlay（固定）」**，不能选应用、不能清除。

- 大卡卡面 `res/layout/card_fixed.xml` 用横向 banner `card_lynkplay.png`
  （来自 DiPlay 的 `common/src/main/res/drawable/ic_carplay_launcher.png`，896×512）；
- 小卡卡面 `res/layout/card_fixed_small.xml` 用方形图标 `card_lynkplay_small.png`
  （来自 DiPlay 的 `common/src/main/res/drawable/ic_carplay.png`，192×192）；
- 这两个布局同时是 provider 的 `android:initialLayout`，**图标是 APK 里的静态资源**，
  开机第一帧就是最终画面，不需要等 `onUpdate`，所以**不会闪**；
- 点击动作（PendingIntent）仍然只能通过 RemoteViews 下发，开机后由 `BootReceiver`
  补一次，属于毫秒级，肉眼无感。

### 其他槽位：运行时图标 + 占位帧

槽位 2..6 的图标是运行时从 `PackageManager` 取的（`getApplicationIcon`），等比缩到
400px 以内，用 `RemoteViews.setImageViewBitmap` 交给桌面。这类卡片**不能完全避免开机闪烁**：

- system_server 重启后桌面拿不到旧的 RemoteViews，会先画 `initialLayout`
  （`card_widget_placeholder.xml`：深色圆角 + 「领克助手卡片」）再换成图标；
- `BootReceiver`（`BOOT_COMPLETED`）和打开助手时都会 `refreshAll()`，把图标补回去；
  `updatePeriodMillis=0` 不会周期刷新，这一发广播是刚需，否则可能一直停在占位帧；
- 占位帧是有意做的：比默认全透明（壁纸直接透出来）观感好；
- 配置好槽位、改填充方案时都会立刻重画，不用等下次开机。

填充方式（裁切 / 拉伸 / 留边）只对非固定槽位生效，`固定` 的 lynkPlay 卡用自己写死的卡面。

**为什么它能出现在「添加卡片」列表**：桌面（`com.android.launcher3`）的小组件过滤
`BaseWidgetVm.isNeedWidget()` 有一条兜底分支：

```java
(displayType == 0) && packageName.startsWith("com.geely")
// 即：主屏组件只要包名以 com.geely 开头即通过
```

实测对照（同一份代码，只改包名）：

| 包名 | 结果 |
| --- | --- |
| `com.geely.lynkcard`（普通类名） | ✅ 出现在「添加卡片」 |
| `io.github.machetehot.lynkassistant` | ❌ 不出现 |

所以本应用的 **applicationId 定为 `com.geely.lynkassistant`**（Java 包名同名）。
这不是官方安装渠道，属于借用厂商命名空间取巧，**固件更新/主题覆盖后可能失效**。

## 已知限制

- 写入 / 删除后**需要重启车机**才在桌面生效，普通应用没权限重启桌面；
- 卡片尺寸写死在 `res/xml/card_widget_large.xml` / `card_widget_small.xml`，改尺寸要改
  XML 重新装机；应用内不提供尺寸设置；
- 该车机桌面把卡片高度锁死在 240px，`minHeight` 无效，没法做真正的高卡（4×2）；
- 非固定槽位的图标不持久化，开机后会先显示占位帧再换成图标（见「桌面卡片」一节）；
  槽位 1（固定 lynkPlay）用的是 APK 内静态图，不受影响；
  部分车机可能限制 `BOOT_COMPLETED`，被拦住时需手动打开一次本应用触发重画；
- 应用商店同步/刷新可能清理 `t_app_info` 记录，届时重新写入即可；
- **安装不是静默的**：必须由系统安装器弹窗确认，且首次要在系统设置里允许本应用
  「安装未知应用」；静默安装需要系统签名；
- **禁用应用做不到**：`CHANGE_COMPONENT_ENABLED_STATE` 是 signature|privileged，
  只能给出 adb 命令自己执行；
- 卸载系统应用会被系统拒绝（普通应用只能删用户应用的数据/卸载用户应用）；
- 扫描 U 盘依赖该目录对本应用可读，部分车机 `/mnt/media_rw/*` 仅 root 可读；
- 工程模式由车机厂商提供，本工具只负责拉起；不同车型的工程模式包名可能不同；
- 不同车机固件的系统属性、桌面实现可能不同，功能③依赖 Geely/OneOS 的商店 provider。

## 免责声明

仅供在**你自己拥有或获授权**的车机上使用，用于安装自己开发或合法获取的应用。
请自行确认车机保修条款与当地法规。作者不对任何误用或由此造成的损失负责。

## License

MIT
