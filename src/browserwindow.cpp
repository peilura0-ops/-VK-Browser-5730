#include "browserwindow.h"

#include <QLineEdit>
#include <QToolButton>
#include <QWebView>
#include <QWebHistory>
#include <QTabWidget>
#include <QVBoxLayout>
#include <QHBoxLayout>
#include <QWidget>
#include <QSizePolicy>
#include <QMenuBar>
#include <QMenu>
#include <QAction>
#include <QSettings>
#include <QMessageBox>

static const char HOME_URL[] = "https://m.vk.com/";

BrowserWindow::BrowserWindow(QWidget *parent)
    : QMainWindow(parent),
      m_address(0), m_tabs(0), m_back(0), m_forward(0),
      m_reload(0), m_home(0), m_newTab(0), m_bookmark(0),
      m_fullscreen(0), m_bookmarksMenu(0)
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
    buttons->setSpacing(1);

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
    m_newTab = new QToolButton(toolbar);
    m_newTab->setText("+");
    m_newTab->setToolTip(tr("Новая вкладка"));
    m_bookmark = new QToolButton(toolbar);
    m_bookmark->setText("*");
    m_bookmark->setToolTip(tr("Добавить закладку"));
    m_fullscreen = new QToolButton(toolbar);
    m_fullscreen->setText(tr("Экран"));

    buttons->addWidget(m_back);
    buttons->addWidget(m_forward);
    buttons->addWidget(m_reload);
    buttons->addWidget(m_home);
    buttons->addWidget(m_newTab);
    buttons->addWidget(m_bookmark);
    buttons->addWidget(m_fullscreen);
    layout->addWidget(toolbar);

    m_tabs = new QTabWidget(central);
    m_tabs->setDocumentMode(true);
    m_tabs->setTabsClosable(true);
    m_tabs->setMovable(true);
    layout->addWidget(m_tabs, 1);

    setCentralWidget(central);
    setWindowTitle(tr("VK Browser 5730"));

    m_bookmarksMenu = menuBar()->addMenu(tr("Закладки"));
    rebuildBookmarksMenu();

    connect(m_address, SIGNAL(returnPressed()), this, SLOT(openAddress()));
    connect(m_back, SIGNAL(clicked()), this, SLOT(goBack()));
    connect(m_forward, SIGNAL(clicked()), this, SLOT(goForward()));
    connect(m_reload, SIGNAL(clicked()), this, SLOT(reloadPage()));
    connect(m_home, SIGNAL(clicked()), this, SLOT(goHome()));
    connect(m_newTab, SIGNAL(clicked()), this, SLOT(createTab()));
    connect(m_bookmark, SIGNAL(clicked()), this, SLOT(addBookmark()));
    connect(m_fullscreen, SIGNAL(clicked()), this, SLOT(toggleFullscreen()));
    connect(m_tabs, SIGNAL(currentChanged(int)), this, SLOT(currentTabChanged(int)));
    connect(m_tabs, SIGNAL(tabCloseRequested(int)), this, SLOT(closeTab(int)));

    createTab();
}

QWebView *BrowserWindow::currentView() const
{
    return qobject_cast<QWebView *>(m_tabs->currentWidget());
}

QWebView *BrowserWindow::makeView(const QUrl &url)
{
    QWebView *view = new QWebView(m_tabs);
    view->setSizePolicy(QSizePolicy::Expanding, QSizePolicy::Expanding);
    connect(view, SIGNAL(urlChanged(QUrl)), this, SLOT(updateAddress(QUrl)));
    connect(view, SIGNAL(titleChanged(QString)), this, SLOT(updateWindowTitle(QString)));
    m_tabs->addTab(view, tr("Загрузка"));
    m_tabs->setCurrentWidget(view);
    view->load(url);
    return view;
}

void BrowserWindow::openAddress()
{
    QString text = m_address->text().trimmed();
    if (text.isEmpty())
        return;
    if (!text.contains("://"))
        text.prepend("https://");
    QWebView *view = currentView();
    if (view)
        view->load(QUrl::fromUserInput(text));
}

void BrowserWindow::updateAddress(const QUrl &url)
{
    QWebView *view = qobject_cast<QWebView *>(sender());
    if (view && view == currentView())
        m_address->setText(url.toString());
}

void BrowserWindow::updateWindowTitle(const QString &title)
{
    QWebView *view = qobject_cast<QWebView *>(sender());
    if (!view)
        return;
    int index = m_tabs->indexOf(view);
    if (index >= 0) {
        QString label = title.isEmpty() ? tr("Страница") : title;
        m_tabs->setTabText(index, label.left(18));
    }
    if (view == currentView())
        setWindowTitle(title.isEmpty() ? tr("VK Browser 5730") : title);
}

void BrowserWindow::goBack()
{
    QWebView *view = currentView();
    if (view) view->back();
}

void BrowserWindow::goForward()
{
    QWebView *view = currentView();
    if (view) view->forward();
}

void BrowserWindow::reloadPage()
{
    QWebView *view = currentView();
    if (view) view->reload();
}

void BrowserWindow::goHome()
{
    QWebView *view = currentView();
    if (view)
        view->load(QUrl(HOME_URL));
}

void BrowserWindow::toggleFullscreen()
{
    if (isFullScreen())
        showNormal();
    else
        showFullScreen();
}

void BrowserWindow::createTab()
{
    makeView(QUrl(HOME_URL));
}

void BrowserWindow::closeTab(int index)
{
    if (m_tabs->count() <= 1) {
        QWebView *view = currentView();
        if (view)
            view->load(QUrl("about:blank"));
        return;
    }
    QWidget *page = m_tabs->widget(index);
    m_tabs->removeTab(index);
    delete page;
}

void BrowserWindow::currentTabChanged(int index)
{
    Q_UNUSED(index);
    QWebView *view = currentView();
    if (!view)
        return;
    m_address->setText(view->url().toString());
    setWindowTitle(view->title().isEmpty() ? tr("VK Browser 5730") : view->title());
}

void BrowserWindow::addBookmark()
{
    QWebView *view = currentView();
    if (!view || view->url().isEmpty())
        return;

    QSettings settings;
    QStringList bookmarks = settings.value("browser/bookmarks").toStringList();
    QString entry = view->title() + "|" + view->url().toString();
    if (!bookmarks.contains(entry))
        bookmarks.append(entry);
    settings.setValue("browser/bookmarks", bookmarks);
    rebuildBookmarksMenu();
}

void BrowserWindow::rebuildBookmarksMenu()
{
    m_bookmarksMenu->clear();
    QAction *addAction = m_bookmarksMenu->addAction(tr("Добавить текущую страницу"));
    connect(addAction, SIGNAL(triggered()), this, SLOT(addBookmark()));
    m_bookmarksMenu->addSeparator();

    QSettings settings;
    QStringList bookmarks = settings.value("browser/bookmarks").toStringList();
    int i;
    for (i = 0; i < bookmarks.size(); ++i) {
        QString entry = bookmarks.at(i);
        int split = entry.indexOf('|');
        QString label = split >= 0 ? entry.left(split) : entry;
        QString url = split >= 0 ? entry.mid(split + 1) : entry;
        QAction *action = m_bookmarksMenu->addAction(label.left(28));
        action->setData(url);
        connect(action, SIGNAL(triggered()), this, SLOT(openBookmark()));
    }
}

void BrowserWindow::openBookmark()
{
    QAction *action = qobject_cast<QAction *>(sender());
    if (!action)
        return;
    QWebView *view = currentView();
    if (view)
        view->load(QUrl(action->data().toString()));
}
