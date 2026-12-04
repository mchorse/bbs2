# BBS 2

This is **BBS 2**, a fork of [BBS FS 2.3.1](https://github.com/Wemppy4/bbs-fs), which is a fork of my [BBS `1.7.7`](https://github.com/mchorse/bbs-mod/). There have been some decision choices that I disagreed with wemppy, so I decided to make my own fork, which features I'd like to see.

This version of BBS mod was written mostly (like 98%) with AI after BBS `1.7.7`. In early BBS FS days (`1.8`, `1.9` and `1.10`) Copilot and Cursor were used, then Claude Opus 4.8 and Fable 5 for BBS FS 2. When BBS FS was forked, I used Claude 4.8 and Fable 5, then Grok 4.6, then ChatGPT Astra 6, and the latest changes were all made with Claude Opus 5-5.5.

Majority of the code was carefully reviewed by me before committing anything into git. For exception: in July, when big changes were made to the animaton system, those changes were checked on the surface level. `1.12.2` and `26.3` versions are basically vibecoded, I have very slight ideas what's going on under the hood there, but `1.12.2` version feels very stable, yet `26.3` isn't uncertain due to lack of reporting.

See `LICENSE.md` for information about the license.

The `1.12.2` branch targets Forge and fully compiles. It includes optional OptiFine integration and requires MixinBooter 11.14 or newer. In-game behavior is not yet verified. See [the porting notes](docs/porting-1.12.2.md) for building, installation, and the remaining runtime checks.
