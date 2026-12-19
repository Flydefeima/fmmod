# Feima's Movements

<p align="center">
  <a href="https://www.minecraft.net/"><img src="https://img.shields.io/badge/Minecraft-1.20--1.20.1-62B47A.svg" alt="Minecraft"></a>
  <a href="https://files.minecraftforge.net/"><img src="https://img.shields.io/badge/Forge-46.x-orange.svg" alt="Forge"></a>
  <a href="https://github.com/Flydefeima/fmmod/blob/main/LICENSE"><img src="https://img.shields.io/badge/License-MIT-blue.svg" alt="License"></a>
  <br>
  <a href="https://www.curseforge.com/minecraft/mc-mods/btpmod"><img src="https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/cozy/available/curseforge_vector.svg" alt="Curseforge"></a>
</p>

---

## Overview / 概述

**Feima's Movements** is a tactical movement addon for Minecraft, focused on FPS-style sliding.

**Feima's Movements** 是一款面向 Minecraft 的战术移动模组，专注于 FPS 风格的滑铲。

---

## Features / 特性

### Slide / 滑铲
- Momentum follows your look direction, limited by a maximum turn angle; speed decays over time and ends when it falls below the end speed.
- 动量跟随视角，但受最大偏转角限制；速度随时间衰减，低于末速度时结束。
### Slide-Jump / 滑铲跳
- Power scales with your current stamina tier.
- 力度随当前耐力档位缩放。
### Stamina / 三档耐力系统
- Speed is divided into three tiers based on remaining stamina (`≥60%` / `30%–60%` / `<30%`), affecting slide speed and more.
- Slide, dive and peek consume stamina.
- Regeneration starts after a short delay once actions stop, and runs independently of the slide state.
- Stamina-driven hunger: any action that consumes stamina also drains hunger proportionally (configurable).
- 根据剩余耐力比例分为三档：`≥60%` / `30%–60%` / `<30%`，影响滑铲速度等。
- 滑铲、飞扑、探头会消耗耐力。
- 停止动作后延迟开始回复，回复独立于滑铲状态。
- 耐力驱动的饥饿系统 —— 任何消耗耐力的动作会按比例额外消耗饥饿值（可配置）。
### Prone & Dive / 趴下与飞扑
- Dive provides a burst of forward momentum and can automatically convert to prone on landing.
- 飞扑提供一段前冲动量，落地后可自动转入趴下。
### Peek / 探头
- The body leans around a foot-anchored pivot.
- When both keys are held, the most recently pressed direction wins (configurable).
- Left/right switching automatically calculates transition time based on travel distance for a smoother continuous feel.
- 身体绕脚底锚点侧倾。
- 同时按住两键时，以最近按下的方向为准（可配置）。
- 左右快速切换时自动根据横移距离计算过渡时间，动作更连贯。
### In-game config screen / 游戏内配置界面
- Compatible with [Cloth Config](https://github.com/shedaniel/cloth-config); shows a notice page if not installed.
- 对 [Cloth Config](https://github.com/shedaniel/cloth-config) 兼容；未安装时会显示提示页。

---

## Controls / 按键

| Key | Action |
|:---:|:---|
| `C` | Slide / 滑铲 |
| `Z` | Prone / Dive / 趴下 / 飞扑 |
| `Q` | Peek Left / 探头（左） |
| `E` | Peek Right / 探头（右） |
| `Space` | Slide-Jump (while sliding) / 滑铲跳 |

> All keys and parameters are adjustable via the config file or the in-game config screen. Changes take effect immediately after saving.
>
> 所有按键和参数均可通过配置文件或游戏内配置界面调整，保存后立即生效。

---

## Config / 配置

All values can be adjusted in the following places:  
所有数值均可在以下位置调整：

1. **In-game menu**
   Mods list → Feima's Movements → Config  
   **游戏内菜单**
   模组列表 → Feima's Movements → Config
2. **Config file**  
   `config/feimamovemod-common.toml`  
   **配置文件**  
   `config/feimamovemod-common.toml`

---

## Requirements / 需求

- Minecraft **1.20** / **1.20.1**
- Forge **46.x**
- Java **17**

---

- Author: Feima
- License: MIT
