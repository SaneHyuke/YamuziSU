# YamuziSU kernel module (from scratch)
# Supports GKI and non-GKI builds (Linux 5.10 - 6.18+, arm64)
#
# In-tree build (driven by Kconfig, see Kbuild):
#   CONFIG_YAMUZISU=y
#
# Out-of-tree / LKM build:
#   make -C <kernel-src-or-headers> M=$PWD ARCH=arm64 [CROSS_COMPILE=...] modules

yamuzisu-y := main.o core_hook.o allowlist.o sucompat.o

ifeq ($(KBUILD_EXTMOD),)
# ---- In-tree build: respect Kconfig symbol ----
obj-$(CONFIG_YAMUZISU) += yamuzisu
else
# ---- Out-of-tree (LKM) build ----
obj-m += yamuzisu
endif

# -Wall -Werror catches regressions early; keep -Wno-unused-parameter
# since kprobe handlers legitimately receive unused regs fields on some archs.
ccflags-y += -Wall -Werror -Wno-unused-parameter

# GKI / LKM friendly: when built out-of-tree, define the symbol ourselves
ifneq ($(KBUILD_EXTMOD),)
ccflags-y += -DCONFIG_YAMUZISU=1
endif

# Build info
$(info -- YamuziSU: building for $(ARCH))
