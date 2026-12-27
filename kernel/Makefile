# YamuziSU kernel module (from scratch)
# Supports GKI and non-GKI builds (Linux 5.10+)

obj-$(CONFIG_YAMUZISU) += yamuzisu.o
yamuzisu-y := main.o core_hook.o allowlist.o sucompat.o

ccflags-y += -Wall -Werror -Wno-unused-parameter
ccflags-y += -I$(srctree)/$(src)

# GKI / LKM friendly
ccflags-y += -DCONFIG_YAMUZISU=1

# Version guard info
$(info -- YamuziSU: building for $(ARCH))
