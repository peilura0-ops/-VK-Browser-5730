#ifndef BROWSERWINDOW_H
#define BROWSERWINDOW_H

#include <QMainWindow>
#include <QUrl>

class QLineEdit;
class QToolButton;
class QWebView;

class BrowserWindow : public QMainWindow
{
    Q_OBJECT

public:
    explicit BrowserWindow(QWidget *parent = 0);

private slots:
    void openAddress();
    void updateAddress(const QUrl &url);
    void updateWindowTitle(const QString &title);
    void goHome();
    void toggleFullscreen();

private:
    QLineEdit *m_address;
    QWebView *m_view;
    QToolButton *m_back;
    QToolButton *m_forward;
    QToolButton *m_reload;
    QToolButton *m_home;
    QToolButton *m_fullscreen;
};

#endif
