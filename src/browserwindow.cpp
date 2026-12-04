#include "browserwindow.h"

#include <QLineEdit>
#include <QToolButton>
#include <QWebView>
#include <QVBoxLayout>
#include <QHBoxLayout>
#include <QWidget>
#include <QSizePolicy>

BrowserWindow::BrowserWindow(QWidget *parent)
    : QMainWindow(parent),
      m_address(0), m_view(0), m_back(0), m_forward(0),
      m_reload(0), m_home(0), m_fullscreen(0)
{
    QWidget *central = new QWidget(this);
    QVBoxLayout *layout = new QVBoxLayout(central);
    layout->setContentsMargins(2, 2, 2, 2);
    layout->setSpacing(2);

    m_address = new QLineEdit(central);
    m_address->setPlaceholderText(tr("Введите адрес"));
    layout->addWidget(m_address);

    QWidget *toolbar = new QWidget(central);
    QHBoxLayout *buttons = new QHBoxLayout(toolbar);
    buttons->setContentsMargins(0, 0, 0, 0);
    buttons->setSpacing(2);

    m_back = new QToolButton(toolbar);
    m_back->setText("<");
    m_back->setToolTip(tr("Назад"));
    m_forward = new QToolButton(toolbar);
    m_forward->setText(">");
    m_forward->setToolTip(tr("Вперёд"));
    m_reload = new QToolButton(toolbar);
    m_reload->setText(tr("Обн."));
    m_home = new QToolButton(toolbar);
    m_home->setText(tr("Дом"));
    m_fullscreen = new QToolButton(toolbar);
    m_fullscreen->setText(tr("Экран"));

    buttons->addWidget(m_back);
    buttons->addWidget(m_forward);
    buttons->addWidget(m_reload);
    buttons->addWidget(m_home);
    buttons->addWidget(m_fullscreen);
    layout->addWidget(toolbar);

    m_view = new QWebView(central);
    m_view->setSizePolicy(QSizePolicy::Expanding, QSizePolicy::Expanding);
    layout->addWidget(m_view, 1);

    setCentralWidget(central);
    setWindowTitle(tr("VK Browser 5730"));

    connect(m_address, SIGNAL(returnPressed()), this, SLOT(openAddress()));
    connect(m_view, SIGNAL(urlChanged(QUrl)), this, SLOT(updateAddress(QUrl)));
    connect(m_view, SIGNAL(titleChanged(QString)), this, SLOT(updateWindowTitle(QString)));
    connect(m_back, SIGNAL(clicked()), m_view, SLOT(back()));
    connect(m_forward, SIGNAL(clicked()), m_view, SLOT(forward()));
    connect(m_reload, SIGNAL(clicked()), m_view, SLOT(reload()));
    connect(m_home, SIGNAL(clicked()), this, SLOT(goHome()));
    connect(m_fullscreen, SIGNAL(clicked()), this, SLOT(toggleFullscreen()));

    m_view->load(QUrl("https://m.vk.com/"));
}

void BrowserWindow::openAddress()
{
    QString text = m_address->text().trimmed();
    if (text.isEmpty())
        return;
    if (!text.contains("://"))
        text.prepend("https://");
    m_view->load(QUrl::fromUserInput(text));
}

void BrowserWindow::updateAddress(const QUrl &url)
{
    m_address->setText(url.toString());
}

void BrowserWindow::updateWindowTitle(const QString &title)
{
    setWindowTitle(title.isEmpty() ? tr("VK Browser 5730") : title);
}

void BrowserWindow::goHome()
{
    m_view->load(QUrl("https://m.vk.com/"));
}

void BrowserWindow::toggleFullscreen()
{
    if (isFullScreen())
        showNormal();
    else
        showFullScreen();
}
