# 小久念喵 · 安卓 3D 建模器

面向安卓平板（已在 vivo Pad3 Pro 适配）的类 SketchUp 建模应用：连线自动成面、推拉挤出、参数化 + 曲面 + 直接建模，支持多尺寸屏幕与横竖屏切换，完全离线运行。

## 关于这个项目

小久念说明喵：第一次在 GitHub 上发东西，此软件完全由豆包制作，本人只提供了思路（因为找了很久没找到能在安卓系统上运行的建模软件，故此自己让 AI 做了一个）。如有不满意和缺陷的地方，可以让自己的 AI 再次修改；欢迎大家完善此软件（可通过 QQ 一起交流 **257784346**，暗号「小久念喵喵喵」）。

## 下载安装

- APK：`apk/XiaoJiuNianMiao-5.0.apk`（759 KB，Android 10+，minSdk 29）
- 版本：5.0（versionCode 33），包名 `com.zj3d.free`
- 签名：自签名证书 CN=ZhiJian3D Free（SHA-256 `77b1213a0c0128896b97e36d67b68ad71462f4c92d9b18ec093c3bf5a202c787`）

平板上下载 APK 后允许「安装未知来源应用」即可安装；同签名可直接覆盖旧版本。

## 主要能力

- 绘图：三维线条绘制，共面线自动成面，面推拉挤出，移动/旋转/缩放
- 参数化：尺寸标注与约束驱动，参数面板修改后模型同步更新
- 曲面：曲面建模与细分，曲面与平面混合编辑
- 直接建模：顶点/边/面直接编辑，布尔运算（并/差/交）
- 视图：透视/轴测/正视/俯视/侧视，剖切查看
- 材质与灯光：材质库、贴图、环境光与阴影
- 导入导出：STL / OBJ / GLB / DXF，工程文件 JSON，PNG 截图
- 触控适配：单指旋转、双指平移缩放、长按呼出快捷菜单

## 工程结构

```
app/src/main/AndroidManifest.xml      清单（应用名「小久念喵」）
app/src/main/java/com/zj3d/free/      WebView 壳 + 文件保存桥
app/src/main/assets/index.html        全部建模逻辑（单文件，Three.js）
app/src/main/assets/vendor/           three.module.js、openskp.js、addons
build-release.sh                      aapt2 + javac + d8 + zipalign + apksigner 构建脚本
```

## 自行构建

需要 JDK 17 与 Android SDK（build-tools 34、platform android-34），修改 `build-release.sh` 顶部的 `JAVA_HOME`、`ANDROID_HOME` 路径后执行：

```bash
./build-release.sh
# 产物：out/XiaoJiuNianMiao-5.0.apk
```

## 说明

- 不依赖网络，全部资源内置；导出文件写入系统「下载/小久念喵」目录。
- 本仓库不包含签名密钥，重新构建请使用自己的 keystore，覆盖安装需与已安装版本签名一致。
