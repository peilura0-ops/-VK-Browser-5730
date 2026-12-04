TEMPLATE = app
TARGET = VKBrowser5730
QT += core gui network webkit

SOURCES += src/main.cpp \
           src/browserwindow.cpp

HEADERS += src/browserwindow.h

symbian {
    TARGET.UID3 = 0xE0005730
    TARGET.CAPABILITY += NetworkServices ReadUserData WriteUserData
    TARGET.EPOCHEAPSIZE = 0x20000 0x800000
    TARGET.EPOCSTACKSIZE = 0x8000
}
