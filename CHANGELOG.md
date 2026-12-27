# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [2.0.0] - 2026-12-27

### Added

- Support Minecraft 26.2, 26.3 and 26.4. There is a separate jar for each of them
- 3D mining viewer (L + V, or `/watson view`) to look at the edits from all sides, replay them, and see figures about the mining pattern
- New main menu with the most used settings
- Tests that start the game, take screenshots and check saving, commands and the viewer

### Changed

- Needs Java 25, like Minecraft itself
- Outlines are drawn all at once and only calculated again when something changed, which is a lot faster with many edits
- Outlines follow the real shape of the block
- Deposit numbers and annotations have a fixed size on the screen, so they can be read from far away
- Stone, deepslate and similar blocks are grey by default, to make the ores stand out. Reset "watson blocks" in the config to get this

### Fixed

- Edits below Y=0 were skipped when loading a saved file
- Output of `/anno list`, `/calc` and other commands was never shown
- `/watson vector true` changed the vectors of placed blocks instead of the vector display
- Messages with a number, like the amount of removed edits, showed "%d" instead
- Stairs were drawn as a full block
- Edits hidden by "actionReverse" were still drawn
- The exact time of CoreProtect results was lost with time zones like EST, CST, PST and +03
- Prism times between 12:00 and 13:00 were off by 12 hours
- Teleports of LogBlock to positions below Y=0 were not recognized. Reset "lb tp" in the config to get this
- Deposit numbers in the world could differ from the numbers of `/watson tp` with more than one world
- Crash when cancelling a replay that was never started
- Screenshots failed when the screenshots folder did not exist

## [1.16.1+1.21.4] - 2026-08-30

### Added

- Support Minecraft 1.21.4

## [1.16.0+1.21.3] - 2025-07-12

### Added

- Support Minecraft 1.21.2-1.21.3
- Image for ModMenu
- Color behind chat message option under "Highlights" section
- Full block outline option under "Outlines" section
- Rolledback custom color and enable config option for it under "Highlights" section (only works with CoreProtect)

### Changed

- CoreProtect lookup header regex filter, you need to manually reset it in the config
- Default color for outline changed to a more visible color and width increased

## [1.15.7+1.21] - 2025-05-31

### Added

- Support Minecraft 1.21.1
- Rewrite Revert action feature to give no errors while building

### Changed

- Changed translation keys

## [1.15.6+1.20.6] - 2024-11-11

### Added

- Support Minecraft 1.20.6
- Update actions

## [1.15.5+1.20.4] - 2024-06-21

### Added

- Support Ledger 1.3.0

## [1.15.4+1.20.4] - 2024-04-22

### Added

- Support Minecraft 1.20.4

## [1.15.3+1.20.2] - 2024-03-29

### Fixed

- Fix BlockEditComparator
- Fix regexes

## [1.15.2+1.20.2] - 2023-11-05

### Added

- Rewrote replay feature

### Fixed

- Network packets crashes/not being read correctly

## [1.10.1+1.16.5] - 2023-11-04

### Added

- Backported some features from 1.20.2

## [1.15.1+1.20.2] - 2023-10-23

### Added

- Support Minecraft 1.20.2

### Fixed

- Cancel replay #37
- Pagination Chat Timeout #40

## [1.15.0+1.20.1] - 2023-06-18

### Added

- Support Minecraft 1.20.1
- Added Modulus divide to calc command

## [1.14.6+1.19.4] - 2023-04-15

### Added

- Support Minecraft 1.19.4

## [1.14.5+1.19.3] - 2023-04-08

### Added

- Support Minecraft 1.19.3

## [1.14.4+1.19.2] - 2023-04-02

### Added

- Support Minecraft 1.19.2

## [1.14.4+1.19.1] - 2023-04-02

### Added

- Support Minecraft 1.19.1

## [1.14.4+1.19.0] - 2023-04-02

### Fixed

- Crash using highlighter

## [1.14.3+1.19.0] - 2023-04-01

### Added

- Support Minecraft 1.19
- Release workflow

### Changes

- Removed slashes from commands in the config