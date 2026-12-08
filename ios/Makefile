export TARGET = iphone:clang:latest:14.0
export ARCHS = arm64 arm64e
export DEBUG = 0

include $(THEOS)/makefiles/common.mk

TWEAK_NAME = WeMod
WeMod_FILES = Tweak.xm
WeMod_CFLAGS = -fobjc-arc
WeMod_FRAMEWORKS = Foundation

include $(THEOS_MAKE_PATH)/tweak.mk
