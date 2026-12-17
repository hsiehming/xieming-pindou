# MARD 拼豆图案生成器

把一张普通图片转换成可以直接照着拼的像素图：每个格子对应一颗豆，自动匹配
**MARD（马尔德）221 色色号**，并给出逐色用量。

![程序界面](docs/screenshot.png)

## 运行

需要 **JDK 8 或更高版本**（不需要 Maven、Gradle 或任何第三方库）。

最简单的方式是双击：

```text
run.bat
```

也可以手动编译运行：

```bat
javac -encoding UTF-8 -d out src\*.java
java -cp out Main
```

在 IntelliJ IDEA 中直接运行 `src/Main.java` 即可。

如果想生成一个可以双击打开的 jar：

```text
build.bat
```

会生成 `MARD-Bead-Maker.jar`。

## 使用流程

1. 点击「打开图片」或把图片拖进窗口。
2. 调整「列数（宽）」；高度会按原图比例自动计算。
3. 选择「最多颜色」，按需要决定是否开启颜色抖动。
4. 预览满意后，点击「导出图纸」得到带网格、行列号、逐格色号和用量图例的 PNG。
5. 也可以导出无网格像素图，或把用量清单复制/导出成 CSV。

支持的图片格式：PNG、JPG/JPEG、BMP、GIF（静态）。
透明 PNG 默认会让透明区域留空，不铺豆。

## 主要功能

- **MARD 221 色色板**：A/B/C/D/E/F/G/H/M 九个色系，色号与实体豆瓶身一致。
- **自动配色**：在 CIE Lab 色彩空间里为每个格子选择最接近的 MARD 豆色。
- **颜色数量限制**：默认 24 色，可在 2–96 色之间调整，方便控制买豆成本。
- **Floyd–Steinberg 抖动**：可选的抖动开关，用来改善大面积渐变。
- **像素预览**：网格、行列号、缩放、鼠标悬停查看单格色号；放大到 16px 左右可显示逐格色号。
- **用量清单**：按用量从多到少排序，显示色号、HEX、色系和颗数。
- **图纸导出**：每格色号 + 行列标尺 + 配色清单，适合打印后对着拼。
- **透明背景**：可保留透明区域为空，也可用白色铺满。
- **手机照片方向**：会读取 JPEG 的 EXIF Orientation 并自动校正，竖拍照片不会变成横的。
- **纯本地处理**：图片不会上传到任何服务器。

## 导出说明

| 导出 | 内容 |
| --- | --- |
| 图纸 PNG | 带网格、行列号、每格 MARD 色号、总用量图例，留空处表示不放豆 |
| 像素图 PNG | 无网格无文字，透明格保留透明通道 |
| 用量 CSV | UTF-8 BOM，Excel 可直接打开；包含色号、HEX、RGB、色系、数量 |
| 复制清单 | 制表符分隔，可直接粘贴到聊天窗口或表格 |

导出的图纸示例（示例图为 `examples/demo.png`）：

![导出的 MARD 拼豆图纸](docs/example-chart.png)

## 转换方法

1. 按目标格数做区域平均缩放（保留透明度覆盖率，避免直接最近邻缩放丢细节）。
2. 把 sRGB 转换到 CIE Lab，用感知色差匹配 MARD 色卡。
3. 用贪心集合覆盖在 221 色中挑选至多 N 个颜色，使整张图的加权 Lab 误差最小。
4. 可选 Floyd–Steinberg 误差扩散，把量化误差分散到相邻格子。
5. 统计每种色号的实际颗数，生成预览、图纸和用量表。

## MARD 色卡说明

色号与 HEX 数据参考公开色卡「拼豆图鉴」的 MARD 221 色官方参考色卡：
<https://pd.anqstar.com/colors>

实际豆子会受批次、光线和屏幕影响产生轻微色差，购买时以品牌当前色卡为准。
本程序为本地配色工具，与 MARD 品牌方无隶属关系。

## 项目结构

```text
src/Main.java                程序入口、外观与中文文案
src/MainFrame.java           主界面和交互
src/BeadConverter.java       缩放、配色、抖动和用量统计
src/ImageLoader.java         图片读取与 JPEG EXIF 方向校正
src/MardPalette.java         MARD 221 色数据与 Lab 色差
src/ChartExporter.java       图纸/像素图/CSV 导出
src/PatternPreviewPanel.java 可缩放网格预览
src/SourcePreviewPanel.java  源图缩略图与拖放
src/UiComponents.java        圆角卡片、按钮等轻量组件
src/Theme.java               字体、颜色和绘制辅助
examples/demo.png            可用来试转换的示例图
```