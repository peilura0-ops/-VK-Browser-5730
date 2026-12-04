#ifndef BROWSERWINDOW_H
#define BROWSERWINDOW_H

#include <QMainWindow>
#include <QUrl>

class QLineEdit;
class QToolButton;
class QWebView;
class QTabWidget;
class QMenu;

class BrowserWindow : public QMainWindow
{
    Q_OBJECT

public:
    explicit BrowserWindow(QWidget *parent = 0);

private slots:
    void openAddress();
    void goBack();
    void goForward();
    void reloadPage();
    void updateAddress(const QUrl &url);
    void updateWindowTitle(const QString &title);
    void goHome();
    void toggleFullscreen();
    void createTab();
    void closeTab(int index);
    void currentTabChanged(int index);
    void addBookmark();
    void openBookmark();

private:
    QWebView *currentView() const;
    QWebView *makeView(const QUrl &url);
    void rebuildBookmarksMenu();

    QLineEdit *m_address;
    QTabWidget *m_tabs;
    QToolButton *m_back;
    QToolButton *m_forward;
    QToolButton *m_reload;
    QToolButton *m_home;
    QToolButton *m_newTab;
    QToolButton *m_bookmark;
    QToolButton *m_fullscreen;
    QMenu *m_bookmarksMenu;
};

#endif
