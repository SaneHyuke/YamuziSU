# YamuziSU kernel module (from scratch)
# Supports GKI and non-GKI builds (Linux 5.10 - 6.18, arm64)

obj-$(CONFIG_YAMUZISU) += yamuzisu.o
yamuzisu-y := main.o core_hook.o allowlist.o sucompat.o

# -Werror catches regressions early; keep -Wno-unused-parameter
# since kprobe handlers legitimately receive unused regs fields on some archs.
ccflags-y += -Wall -Werror -Wno-unused-parameter
ccflags-y += -I$(srctree)/$(src)

# GKI / LKM friendly: allow building as out-of-tree module
ccflags-y += -DCONFIG_YAMUZISU=1

# Build info
$(info -- YamuziSU: building for $(ARCH), kernel $(KERNELRELEASE))
