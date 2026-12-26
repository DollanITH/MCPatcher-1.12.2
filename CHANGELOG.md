# Changelog

## 1.12.2 移植版 0.2.0

- 修复玻璃板上下形状不同时的 CTM 连接判断，仅连接实际被相邻玻璃板覆盖的面段，避免 T 形交叉处丢失顶边。
- 按实际覆盖范围剔除同色玻璃板之间的顶面和底面，保留不同染色与未覆盖部分。
- 统一玻璃板模型的 UV 和剔除面设置，并补齐两个未连接侧面模型。
- 修正 CTM 底面连接方向和资源包规则优先级，避免低优先级贴图规则覆盖高优先级方块规则。
- 修复与内置包同名的外部资源包扫描；半透明玻璃板渲染不再影响铁栏杆。
- 保留原有方向光照，增加玻璃板全部连接形状与截图场景的回归测试。

以下保留原项目版本历史。

## [0.2.1] - 2025-11-29

### Fixed

- Late Mixins not loading, which was breaking Damage Indicators and WDMla compat

## [0.2.0] - 2025-11-29

### Changed

- **Breaking:** Reworked config system
- Random Mob texture loading now avoids loading missing textures

### Added

- Initial support for Connected Item Textures (type=item/armor only)

### Fixed

- Incorrectly mapped CTM Sides ([#7](https://github.com/vfx-dev/Right-Proper-MCPatcher/issues/7))
- Random Mob property aliasing ([#8](https://github.com/vfx-dev/Right-Proper-MCPatcher/issues/8))
- Handling of Random Mob legacy min/max height values ([#6](https://github.com/vfx-dev/Right-Proper-MCPatcher/issues/6))

## [0.1.2] - 2025-09-25

### Changed

- Updated zh_CN translations

## [0.1.1] - 2025-09-22

### Added

- zh_CN translations

### Fixed

- Fixed v+h/h+v ctms being switched

## [0.1.0] - 2025-09-20

_Initial release._