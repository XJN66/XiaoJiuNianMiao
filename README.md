# 小久念喵 · 安卓 3D 建模器

面向安卓平板（已在 vivo Pad3 Pro 适配）的类 SketchUp 建模应用：连线自动成面、推拉挤出、参数化 + 曲面 + 直接建模，支持多尺寸屏幕与横竖屏切换，完全离线运行。

宣传视频（B 站）：https://www.bilibili.com/video/BV1BUUWzqEX2/

## 关于这个项目

小久念说明喵：第一次在 GitHub 上发东西，此软件完全由豆包制作，本人只提供了思路（因为找了很久没找到能在安卓系统上运行的建模软件，故此自己让 AI 做了一个）。如有不满意和缺陷的地方，可以让自己的 AI 再次修改；欢迎大家完善此软件（可通过 QQ 一起交流 **257784346**，暗号「小久念喵喵喵」）。

## 下载安装

- 最新 APK：`apk/XiaoJiuNianMiao-5.2.0.apk`（679 KB，Android 10+，minSdk 29）
- 版本：5.2.0（versionCode 36），包名 `com.zj3d.free`
- 旧版本：`apk/XiaoJiuNianMiao-5.0.apk`（759 KB，versionCode 33）
- 签名：自签名证书 CN=ZhiJian3D Free（SHA-256 `77b1213a0c0128896b97e36d67b68ad71462f4c92d9b18ec093c3bf5a202c787`）

平板上下载 APK 后允许「安装未知来源应用」即可安装；同签名可直接覆盖旧版本。

## 5.2.0 更新

- 新增「格式 / 版本转换器」：把模型导出成 FBX（3ds Max / Maya）、DAE（SketchUp 可直接打开）、3DS（旧版 Max 与多数引擎支持）——SketchUp 的 .skp 与 3ds Max 的 .max 是封闭格式，写不进去，用这三种格式互通
- 导出可选用厘米或毫米，单位和层级尽量保留；三角面可按顶点数截断，兼容性最好
- 导入增强：按文件头嗅探真实格式（扩展名被微信 / QQ 改掉也能认）；大文件走原生层 base64 兜底通道；导入前清洗异常坐标、补法线、去线框，减少破损缺面
- 修复：新建 / 清空时导入的模型残留在场景里（此前漏清 importGroup）
- 触控增强：三指轻点、双指轻点的手势与松手恢复更跟手，缩放不再把模型甩飞或穿地
- 交互：Shapr3D 式数字键盘（可直接输 `1200`、`1200x600`、`600+`），空白处双击回到选择工具，点按区更大
- 性能：转视角 / 拖拽期间自动降低渲染采样

## 主要能力

- 绘图：三维线条绘制，共面线自动成面，面推拉挤出，移动/旋转/缩放
- 参数化：尺寸标注与约束驱动，参数面板修改后模型同步更新
- 曲面：曲面建模与细分，曲面与平面混合编辑
- 直接建模：顶点/边/面直接编辑，布尔运算（并/差/交）
- 视图：透视/轴测/正视/俯视/侧视，剖切查看
- 材质与灯光：材质库、贴图、环境光与阴影
- 导入导出：SKP / STL / OBJ / GLB / DXF 导入，导出 STL / OBJ / GLB / DXF / FBX / DAE / 3DS，工程文件 JSON，PNG 截图
- 触控适配：单指旋转、双指平移缩放、长按呼出快捷菜单

## 工程结构

```
app/src/main/AndroidManifest.xml      清单（应用名「小久念喵」）
app/src/main/java/com/zj3d/free/      WebView 壳 + 文件保存 / 导入桥
app/src/main/assets/index.html        全部建模逻辑（单文件，Three.js）
app/src/main/assets/vendor/           three.module.min.js、openskp.js、addons
build-release.sh                      aapt2 + javac + d8 + zipalign + apksigner 构建脚本
```

## 自行构建

需要 JDK 17 与 Android SDK（build-tools 34、platform android-34），修改 `build-release.sh` 顶部的 `JAVA_HOME`、`ANDROID_HOME` 路径后执行：

```bash
./build-release.sh
# 产物：out/XiaoJiuNianMiao-5.2.0.apk
```

## 说明

- 不依赖网络，全部资源内置；导出文件写入系统「下载/小久念喵喵喵」目录。
- 本仓库不包含签名密钥，重新构建请使用自己的 keystore，覆盖安装需与已安装版本签名一致。
