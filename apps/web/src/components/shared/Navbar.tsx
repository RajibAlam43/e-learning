'use client'

import { useState, useEffect, useRef } from 'react'
import Link from 'next/link'
import Image from 'next/image'
import { usePathname, useRouter } from 'next/navigation'
import { useTranslations, useLocale } from 'next-intl'
import { Search, Globe, ShoppingCart, Menu, X, LayoutDashboard, LogOut, ChevronDown } from 'lucide-react'
import { useAuthStore } from '@/store/auth.store'
import { useCartStore } from '@/store/cart.store'
import { useLogout } from '@/hooks/useAuth'
import { ROUTES } from '@/constants/routes'
import { setLocaleCookie } from '@/lib/locale-cookie'
import { useDialogFocus } from '@/hooks/useDialogFocus'
import { DropdownMenu, DropdownMenuTrigger, DropdownMenuContent, DropdownMenuItem, DropdownMenuSeparator } from '@/components/ui/dropdown-menu'

const LOCALE_OPTIONS = [
  { code: 'en', label: 'En' },
  { code: 'bn', label: 'বাং' },
]

export function Navbar() {
  const t = useTranslations('nav')
  const locale = useLocale()
  const router = useRouter()
  const pathname = usePathname()
  const [mobileOpen, setMobileOpen] = useState(false)
  const [scrolled, setScrolled] = useState(false)
  const [search, setSearch] = useState('')
  const { isAuthenticated, user, isSessionReady } = useAuthStore()
  const cartCount = useCartStore((s) => (s.hasHydrated ? s.items.length : 0))
  const logoutMutation = useLogout()
  const [profileOpen, setProfileOpen] = useState(false)
  const ready = isSessionReady
  const profileRef = useRef<HTMLDivElement>(null)
  const navigationRef = useRef<HTMLDivElement>(null)
  const headerRowRef = useRef<HTMLDivElement>(null)
  const leftRef = useRef<HTMLDivElement>(null)
  const logoRef = useRef<HTMLAnchorElement>(null)
  const actionsRef = useRef<HTMLDivElement>(null)
  const linkMeasureRef = useRef<HTMLDivElement>(null)
  const moreMeasureRef = useRef<HTMLSpanElement>(null)
  const placeholderMeasureRef = useRef<HTMLSpanElement>(null)
  const searchFormRef = useRef<HTMLFormElement>(null)
  const searchButtonRef = useRef<HTMLButtonElement>(null)
  const searchInputRef = useRef<HTMLInputElement>(null)
  const [overflowLevel, setOverflowLevel] = useState<0 | 2 | 3 | 4>(0)
  const [searchMinWidth, setSearchMinWidth] = useState(120)
  const [searchIconMinWidth, setSearchIconMinWidth] = useState(64)
  const [desktopNav, setDesktopNav] = useState(false)
  const [compactSearch, setCompactSearch] = useState(false)
  const [searchExpanded, setSearchExpanded] = useState(false)
  const [moreOpen, setMoreOpen] = useState(false)
  useDialogFocus(mobileOpen, navigationRef, () => setMobileOpen(false))

  // Close profile dropdown on outside click
  useEffect(() => {
    if (!profileOpen) return
    const close = (e: MouseEvent) => {
      if (profileRef.current && !profileRef.current.contains(e.target as Node)) {
        setProfileOpen(false)
      }
    }
    document.addEventListener('mousedown', close)
    return () => document.removeEventListener('mousedown', close)
  }, [profileOpen])

  const initials = user?.fullName
    ? user.fullName.split(' ').map((n) => n[0]).join('').toUpperCase().slice(0, 2)
    : '?'

  const switchLocale = (code: string) => {
    setLocaleCookie(code)
    router.refresh()
  }

  const submitSearch = (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const query = search.trim()
    router.push(query ? `/courses?search=${encodeURIComponent(query)}` : '/courses')
    setMobileOpen(false)
    setSearchExpanded(false)
  }

  const expandCompactSearch = () => {
    const input = searchInputRef.current
    const placeholder = placeholderMeasureRef.current
    if (!desktopNav && input && placeholder && (compactSearch || input.getBoundingClientRect().width < placeholder.getBoundingClientRect().width + 4)) {
      setSearchExpanded(true)
      return true
    }
    return false
  }

  useEffect(() => {
    if (searchExpanded) searchInputRef.current?.focus()
  }, [searchExpanded])

  useEffect(() => {
    if (!searchExpanded) return
    const closeOutside = (event: PointerEvent | FocusEvent) => {
      if (event.target instanceof Node && !searchFormRef.current?.contains(event.target)) setSearchExpanded(false)
    }
    document.addEventListener('pointerdown', closeOutside)
    document.addEventListener('focusin', closeOutside)
    return () => {
      document.removeEventListener('pointerdown', closeOutside)
      document.removeEventListener('focusin', closeOutside)
    }
  }, [searchExpanded])

  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 10)
    window.addEventListener('scroll', onScroll, { passive: true })
    return () => window.removeEventListener('scroll', onScroll)
  }, [])

  useEffect(() => {
    document.body.style.overflow = mobileOpen ? 'hidden' : ''
    return () => {
      document.body.style.overflow = ''
    }
  }, [mobileOpen])

  const navLinks = [
    { key: 'home', label: t('home'), href: ROUTES.home },
    { key: 'programs', label: t('programs'), href: ROUTES.programs },
    { key: 'courses', label: t('courses'), href: ROUTES.courses },
    { key: 'aboutUs', label: t('aboutUs'), href: '/about' },
    { key: 'faculty', label: t('faculty'), href: '/faculty' },
    { key: 'blog', label: t('blog'), href: '/blogs' },
    { key: 'contact', label: t('contact'), href: ROUTES.contact },
  ]
  const overflowLinks = navLinks.filter(link => overflowLevel > 0 && (
    link.key === 'faculty' || link.key === 'contact' || (overflowLevel >= 3 && link.key === 'blog') || (overflowLevel === 4 && link.key === 'aboutUs')
  ))

  useEffect(() => {
    const row = headerRowRef.current
    const left = leftRef.current
    const logo = logoRef.current
    const actions = actionsRef.current
    const links = linkMeasureRef.current
    const more = moreMeasureRef.current
    const placeholder = placeholderMeasureRef.current
    const searchForm = searchFormRef.current
    const searchButton = searchButtonRef.current
    if (!row || !left || !logo || !actions || !links || !more || !placeholder || !searchForm || !searchButton) return

    let active = true
    const measure = () => {
      if (!active) return
      const rowStyle = getComputedStyle(row)
      const innerWidth = row.getBoundingClientRect().width - parseFloat(rowStyle.paddingLeft) - parseFloat(rowStyle.paddingRight)
      const gap = parseFloat(rowStyle.columnGap)
      const leftGap = parseFloat(getComputedStyle(left).columnGap)
      const searchStyle = getComputedStyle(searchForm)
      const searchChrome = searchButton.getBoundingClientRect().width + parseFloat(searchStyle.columnGap)
        + parseFloat(searchStyle.paddingLeft) + parseFloat(searchStyle.paddingRight)
        + parseFloat(searchStyle.borderLeftWidth) + parseFloat(searchStyle.borderRightWidth)
      const minimum = Math.ceil(placeholder.getBoundingClientRect().width + searchChrome + 4)
      const logoWidth = logo.getBoundingClientRect().width || Number(logo.querySelector('img')?.getAttribute('width') ?? 83)
      const minimumLeft = logoWidth + leftGap + minimum
      const available = innerWidth - actions.getBoundingClientRect().width - minimumLeft - gap * 2
      const widths = Array.from(links.children).map(item => item.getBoundingClientRect().width)
      const linkGap = parseFloat(getComputedStyle(links).columnGap)
      const required = (hidden: number[]) => {
        const shown = widths.filter((_, index) => !hidden.includes(index))
        if (hidden.length) shown.push(more.getBoundingClientRect().width)
        return shown.reduce((sum, width) => sum + width, 0) + (shown.length - 1) * linkGap
      }
      // Below md, account actions live in the drawer, so keep its menu button visible.
      const desktop = window.matchMedia('(min-width: 768px)').matches && required([3, 4, 5, 6]) <= available - 2
      const level = required([]) <= available - 2 ? 0
        : required([4, 6]) <= available - 2 ? 2
          : required([4, 5, 6]) <= available - 2 ? 3 : 4
      setSearchMinWidth(minimum)
      setSearchIconMinWidth(Math.ceil(searchChrome + 4))
      setOverflowLevel(level)
      setDesktopNav(desktop)
      setCompactSearch(!desktop && searchForm.getBoundingClientRect().width < minimum)
      if (desktop) { setMobileOpen(false); setSearchExpanded(false) }
      if (!desktop || level === 0) setMoreOpen(false)
    }
    const observer = new ResizeObserver(measure)
    for (const element of [row, actions, links, more, placeholder, searchForm]) observer.observe(element)
    window.addEventListener('resize', measure)
    void document.fonts.ready.then(measure)
    measure()
    return () => {
      active = false
      observer.disconnect()
      window.removeEventListener('resize', measure)
    }
  }, [locale])

  return (
    <>
      <header
        className={`sticky top-0 z-50 w-full bg-white transition-shadow duration-200 ${
          scrolled ? 'shadow-[0px_1px_3px_0px_rgba(0,0,0,0.08)]' : ''
        }`}
      >
        <div ref={headerRowRef} className="container mx-auto flex items-center justify-between gap-4 px-5 py-2 max-[400px]:gap-2">
          {/* Left: Logo + Search */}
          <div ref={leftRef} className="flex flex-1 items-center gap-4 min-w-0 md:gap-6 max-[400px]:gap-2">
            <Link
              ref={logoRef}
              href="/"
              onClick={(event) => {
                if (pathname !== '/' || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey || event.button !== 0) return
                event.preventDefault()
                setMobileOpen(false)
                setProfileOpen(false)
                window.scrollTo({ top: 0, left: 0, behavior: 'instant' })
              }}
              className={`${searchExpanded ? 'hidden' : 'flex'} items-center gap-2 shrink-0 transition-opacity duration-200 hover:opacity-80`}
            >
              <Image
                src="/images/logo.svg"
                alt="GII Logo"
                width={83}
                height={50}
                className="h-auto shrink-0 max-[400px]:w-14"
                sizes="83px"
                loading="eager"
              />
            </Link>

            <form
              ref={searchFormRef}
              role="search"
              action="/courses"
              method="get"
              onSubmit={submitSearch}
              style={{ minWidth: desktopNav ? searchMinWidth : searchIconMinWidth }}
              className="flex items-center gap-2 rounded-xl border border-solid border-[var(--color-brand-primary-50)] p-2 transition-all duration-200 focus-within:border-[var(--color-secondary-blue-400)] focus-within:shadow-[0_0_0_3px_rgba(59,130,246,0.15)] w-[180px] sm:w-[200px] md:w-[200px] lg:w-[295px] max-md:flex-1 max-[400px]:gap-1 max-[400px]:p-1"
            >
              <label htmlFor="course-search" className="sr-only">
                {t('searchCourses')}
              </label>
              <button ref={searchButtonRef} type="submit" onClick={event => { if (!searchExpanded && expandCompactSearch()) event.preventDefault() }} aria-label={t('searchCourses')} className="flex h-8 w-8 shrink-0 cursor-pointer items-center justify-center rounded-md text-[var(--color-brand-primary-200)] hover:bg-[var(--color-secondary-blue-50)] hover:text-[#1d4ed8] focus-visible:outline-2 focus-visible:outline-[#2563eb]">
                <Search className="h-6 w-6" strokeWidth={1.5} aria-hidden />
              </button>
              <input
                ref={searchInputRef}
                id="course-search"
                name="search"
                type="search"
                value={search}
                onFocus={expandCompactSearch}
                onKeyDown={event => {
                  if (event.key === 'Escape' && searchExpanded) {
                    setSearchExpanded(false)
                    searchButtonRef.current?.focus()
                  }
                }}
                onChange={(event) => setSearch(event.target.value)}
                placeholder={compactSearch && !searchExpanded ? '' : t('courses')}
                className="min-w-0 w-full bg-transparent font-sans text-sm leading-[150%] text-[var(--color-text-body-secondary)] placeholder:text-[var(--color-brand-primary-200)] outline-none [&::-webkit-search-cancel-button]:appearance-none"
              />
              {searchExpanded && <button type="button" aria-label={t('closeSearch')} onClick={() => { setSearchExpanded(false); searchButtonRef.current?.focus() }} className="flex h-8 w-8 shrink-0 items-center justify-center rounded-md text-[var(--color-text-body-secondary)] hover:bg-[var(--color-secondary-blue-50)] focus-visible:outline-2 focus-visible:outline-[#2563eb]"><X className="h-4 w-4" aria-hidden /></button>}
            </form>
          </div>

          {/* Middle: Nav links */}
          <nav aria-label="Primary" className={`${desktopNav ? 'flex' : 'hidden'} shrink-0 items-center gap-6 flex-row justify-center`}>
            {navLinks.filter(link => !overflowLinks.includes(link)).map((link) => (
              <Link
                key={link.label}
                href={link.href}
                className="whitespace-nowrap font-sans text-sm leading-5 font-normal text-[var(--color-text-body-secondary)] transition-colors duration-200 hover:text-[#1d4ed8]"
              >
                {link.label}
              </Link>
            ))}
            {overflowLinks.length > 0 && <DropdownMenu open={moreOpen} onOpenChange={setMoreOpen}>
              <DropdownMenuTrigger className="inline-flex h-11 items-center gap-1 whitespace-nowrap font-sans text-sm leading-5 font-normal text-[var(--color-text-body-secondary)] transition-colors hover:text-[#1d4ed8] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#2563eb]">
                {t('more')}<ChevronDown className="h-4 w-4" aria-hidden />
              </DropdownMenuTrigger>
              <DropdownMenuContent align="end" className="min-w-40 bg-white text-[var(--color-text-body-secondary)]">
                {overflowLinks.map(link => <DropdownMenuItem key={link.key} render={<Link href={link.href} />} className="min-h-11 px-3 font-sans text-sm" onClick={() => setMoreOpen(false)}>{link.label}</DropdownMenuItem>)}
                <DropdownMenuSeparator className="md:hidden" />
                <DropdownMenuItem className="min-h-11 px-3 md:hidden" onClick={() => { switchLocale(locale === 'bn' ? 'en' : 'bn'); setMoreOpen(false) }}><Globe className="h-4 w-4" aria-hidden />{locale === 'bn' ? 'English' : 'বাংলা'}</DropdownMenuItem>
                {ready && (isAuthenticated ? <>
                  <DropdownMenuItem render={<Link href={ROUTES.student.dashboard} />} className="min-h-11 px-3 md:hidden" onClick={() => setMoreOpen(false)}>{t('dashboard')}</DropdownMenuItem>
                  <DropdownMenuItem disabled={logoutMutation.isPending} className="min-h-11 px-3 md:hidden" onClick={() => { setMoreOpen(false); logoutMutation.mutate() }}>{t('logout')}</DropdownMenuItem>
                </> : <>
                  <DropdownMenuItem render={<Link href={ROUTES.login} />} className="min-h-11 px-3 md:hidden" onClick={() => setMoreOpen(false)}>{t('login')}</DropdownMenuItem>
                  <DropdownMenuItem render={<Link href={ROUTES.signup} />} className="min-h-11 px-3 md:hidden" onClick={() => setMoreOpen(false)}>{t('signup')}</DropdownMenuItem>
                </>)}
              </DropdownMenuContent>
            </DropdownMenu>}
          </nav>

          {/* Right: Cart and language, with account actions on desktop */}
          <div ref={actionsRef} className={`${searchExpanded ? 'hidden' : 'flex'} items-center justify-end gap-1 shrink-0 md:gap-3`}>
            <Link
              href="/cart"
              aria-label={cartCount > 0 ? `Shopping cart, ${cartCount} items` : 'Shopping cart'}
              className="relative flex h-11 w-11 items-center justify-center rounded-sm transition-colors duration-200 hover:bg-[var(--color-neutral-100)] cursor-pointer shrink-0 max-[320px]:hidden"
            >
              <ShoppingCart
                className="h-5 w-5 text-[var(--color-secondary-blue-600)]"
                strokeWidth={1.5}
              />
              {cartCount > 0 && (
                <span className="absolute top-1 right-1 flex h-4 min-w-4 items-center justify-center rounded-full bg-[#b45309] px-1 font-sans text-[10px] font-semibold leading-none text-[#fffbeb]">
                  {cartCount > 9 ? '9+' : cartCount}
                </span>
              )}
            </Link>

            <button
              type="button"
              onClick={() => {
                const next = LOCALE_OPTIONS.find((l) => l.code !== locale) ?? { code: 'en', label: 'En' }
                switchLocale(next.code)
              }}
              className="flex h-11 min-w-11 shrink-0 items-center justify-center gap-[3px] rounded-sm bg-[var(--color-secondary-blue-50)] px-2 font-sans text-sm md:text-base leading-none text-[#1d4ed8] transition-colors duration-200 hover:bg-[var(--color-secondary-blue-50)]/70 hover:text-[var(--color-secondary-blue-600)] cursor-pointer"
              aria-label="Change language"
            >
              <Globe className="hidden h-5 w-5 text-[var(--color-secondary-blue-600)] md:block" aria-hidden />
              <span>{LOCALE_OPTIONS.find((l) => l.code !== locale)?.label ?? 'En'}</span>
            </button>

            <div className="hidden md:flex items-center justify-end gap-3 shrink-0">
              {!ready ? (
                <div className="h-9 w-9 rounded-full bg-gray-200 animate-pulse" />
              ) : isAuthenticated && user ? (
                <div ref={profileRef} className="relative">
                  <button
                    type="button"
                    onClick={() => setProfileOpen(!profileOpen)}
                    aria-label="Open account menu"
                    aria-expanded={profileOpen}
                    aria-controls="account-menu"
                    className="flex h-9 w-9 items-center justify-center rounded-full bg-[var(--color-secondary-blue-600)] text-sm font-semibold text-white transition-opacity duration-200 hover:opacity-90 cursor-pointer"
                  >
                    {initials}
                  </button>

                  {profileOpen && (
                    <div id="account-menu" className="absolute right-0 top-full z-50 mt-2 w-64 overflow-hidden rounded-xl border border-[#e5e7eb] bg-white shadow-lg">
                      {/* User info */}
                      <div className="border-b border-[#e5e7eb] px-4 py-3">
                        <p className="m-0 text-sm font-semibold text-[#1b1c1a] truncate">
                          {user.fullName}
                        </p>
                        <p className="m-0 mt-0.5 text-xs text-[#71717a] truncate">
                          {user.email || user.phone}
                        </p>
                      </div>

                      {/* Actions */}
                      <div className="p-1.5">
                        <Link
                          href={ROUTES.student.dashboard}
                          onClick={() => setProfileOpen(false)}
                          className="flex items-center gap-3 rounded-lg px-3 py-2 text-sm text-[#5e5f5c] transition-colors duration-150 hover:bg-[#f5f5f5] no-underline"
                        >
                          <LayoutDashboard className="h-4 w-4 text-[#71717a]" />
                          {t('dashboard')}
                        </Link>
                        <button
                          type="button"
                          onClick={() => logoutMutation.mutate()}
                          disabled={logoutMutation.isPending}
                          className="flex w-full items-center gap-3 rounded-lg px-3 py-2 text-sm text-red-600 transition-colors duration-150 hover:bg-red-50 cursor-pointer disabled:opacity-50"
                        >
                          <LogOut className="h-4 w-4" />
                          {t('logout')}
                        </button>
                      </div>
                    </div>
                  )}
                </div>
              ) : (
                <>
                  <Link
                    href={ROUTES.login}
                    className="hidden h-11 items-center justify-center gap-3 rounded-lg px-4 transition-colors duration-200 hover:bg-[var(--color-secondary-blue-50)] md:flex lg:flex"
                  >
                    <span className="font-sans text-base font-medium leading-6 text-[var(--color-secondary-blue-600)]">
                      {t('login')}
                    </span>
                  </Link>
                  <Link
                    href={ROUTES.signup}
                    className="btn-gold-gradient flex h-11 items-center justify-center gap-2 overflow-hidden rounded-md px-5 py-2.5 font-sans text-base font-semibold leading-6 text-white transition-all duration-200 hover:opacity-90 hover:scale-[1.02]"
                  >
                    {t('getStarted')}
                  </Link>
                </>
              )}
            </div>

            {/* Mobile hamburger */}
            <button
              type="button"
              onClick={() => setMobileOpen(true)}
              aria-label="Open menu"
              aria-expanded={mobileOpen}
              aria-controls="mobile-navigation"
              className={`${desktopNav ? 'hidden' : 'flex'} h-11 w-11 items-center justify-center rounded-sm transition-colors duration-200 hover:bg-[var(--color-neutral-100)]`}
            >
              <Menu className="h-6 w-6 text-[var(--color-text-body-secondary)]" />
            </button>
          </div>
        </div>
        <div aria-hidden="true" className="pointer-events-none invisible fixed inset-0 overflow-hidden">
          <div ref={linkMeasureRef} className="flex w-max gap-6 font-sans text-sm leading-5 font-normal">
            {navLinks.map(link => <span key={link.key} className="shrink-0 whitespace-nowrap">{link.label}</span>)}
          </div>
          <span ref={moreMeasureRef} className="inline-flex items-center gap-1 whitespace-nowrap font-sans text-sm leading-5 font-normal">{t('more')}<ChevronDown className="h-4 w-4" /></span>
          <span ref={placeholderMeasureRef} className="inline-block whitespace-nowrap font-sans text-sm leading-[150%]">{t('courses')}</span>
        </div>
      </header>

      {/* Backdrop */}
      <div
        className={`fixed inset-0 z-50 bg-black/40 transition-opacity duration-300 ${desktopNav ? 'hidden' : ''} ${
          mobileOpen ? 'opacity-100' : 'pointer-events-none opacity-0'
        }`}
        onClick={() => setMobileOpen(false)}
        aria-hidden="true"
      />

      {/* Mobile Drawer */}
      <div
        id="mobile-navigation"
        ref={navigationRef}
        tabIndex={-1}
        role="dialog"
        aria-modal="true"
        aria-label="Navigation menu"
        aria-hidden={!mobileOpen}
        inert={!mobileOpen}
        className={`fixed inset-y-0 left-0 z-50 w-[280px] max-w-full overflow-y-auto bg-white shadow-2xl transition-transform duration-300 ease-in-out ${desktopNav ? 'hidden' : ''} ${
          mobileOpen ? 'translate-x-0' : '-translate-x-full'
        }`}
      >
        <div className="flex h-16 items-center justify-between border-b border-neutral-100 px-5">
          <span className="font-sans text-sm font-semibold text-[var(--color-text-headline-primary)]">
            {t('menu')}
          </span>
          <button
            type="button"
            onClick={() => setMobileOpen(false)}
            aria-label="Close menu"
            className="flex h-10 w-10 items-center justify-center rounded-sm transition-colors duration-200 hover:bg-[var(--color-neutral-100)]"
          >
            <X className="h-5 w-5 text-[var(--color-text-body-secondary)]" />
          </button>
        </div>

        <nav className="flex flex-col gap-1 p-4">
          {navLinks.map((link) => (
            <Link
              key={link.label}
              href={link.href}
              onClick={() => setMobileOpen(false)}
              className="rounded-lg px-4 py-3 font-sans text-base font-normal text-[var(--color-text-body-secondary)] transition-colors duration-200 hover:bg-[var(--color-neutral-100)] hover:text-[#1d4ed8]"
            >
              {link.label}
            </Link>
          ))}
        </nav>

        <div className="mt-auto border-t border-neutral-100 p-4">
          <Link
            href="/cart"
            onClick={() => setMobileOpen(false)}
            className="mb-3 hidden min-h-11 items-center justify-center gap-2 rounded-md border border-[var(--color-secondary-blue-200)] bg-[var(--color-secondary-blue-50)] px-5 py-3 font-sans text-base font-semibold text-[var(--color-secondary-blue-600)] transition-colors hover:bg-[var(--color-secondary-blue-100)] max-[320px]:flex"
          >
            <ShoppingCart className="h-5 w-5 shrink-0" strokeWidth={1.5} aria-hidden />
            <span>{t('cart')}</span>
            {cartCount > 0 && <span className="rounded-full bg-[#b45309] px-2 text-xs font-semibold text-[#fffbeb]">{cartCount > 9 ? '9+' : cartCount}</span>}
          </Link>
          {!ready ? (
            <div className="h-11 rounded-md bg-gray-200 animate-pulse" />
          ) : isAuthenticated ? (
            <div className="flex flex-col gap-2">
              <Link
                href={ROUTES.student.dashboard}
                onClick={() => setMobileOpen(false)}
                className="block w-full rounded-md bg-[var(--color-secondary-blue-50)] px-5 py-3 text-center font-sans text-base font-semibold text-[var(--color-secondary-blue-600)] transition-colors duration-200 hover:bg-[var(--color-secondary-blue-50)]/70"
              >
                {t('dashboard')}
              </Link>
              <button
                type="button"
                onClick={() => { setMobileOpen(false); logoutMutation.mutate() }}
                disabled={logoutMutation.isPending}
                className="block w-full rounded-md border border-red-200 px-5 py-3 text-center font-sans text-base font-semibold text-red-600 transition-colors duration-200 hover:bg-red-50 cursor-pointer disabled:opacity-50"
              >
                {t('logout')}
              </button>
            </div>
          ) : (
            <div className="flex flex-col gap-2">
              <Link
                href={ROUTES.login}
                onClick={() => setMobileOpen(false)}
                className="block w-full rounded-md border border-[var(--color-secondary-blue-200)] px-5 py-3 text-center font-sans text-base font-semibold text-[var(--color-secondary-blue-600)] transition-colors duration-200 hover:bg-[var(--color-secondary-blue-50)]"
              >
                {t('login')}
              </Link>
              <Link
                href={ROUTES.signup}
                onClick={() => setMobileOpen(false)}
                className="btn-gold-gradient block w-full rounded-md px-5 py-3 text-center font-sans text-base font-semibold text-white transition-all duration-200 hover:opacity-90"
              >
                {t('getStarted')}
              </Link>
            </div>
          )}
        </div>
      </div>
    </>
  )
}
