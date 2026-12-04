#include <QApplication>
#include "browserwindow.h"

int main(int argc, char *argv[])
{
    QApplication app(argc, argv);
    QCoreApplication::setOrganizationName("Peilura0");
    QCoreApplication::setApplicationName("VKBrowser5730");

    BrowserWindow window;
    window.show();
    return app.exec();
}
