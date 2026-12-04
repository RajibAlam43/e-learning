import Image from 'next/image'
import Link from 'next/link'
import { ChevronRight } from 'lucide-react'
import { getLocale, getTranslations } from 'next-intl/server'
import { createServerApiClient } from '@/lib/server-api-client'
import type { BlogPage, BlogPost } from '@/services/blog.service'
function SideCard({post}:{post:BlogPost}) {
 return <Link href={`/blogs/${post.slug}`} className="flex items-start gap-4 rounded-lg p-2 no-underline transition-all duration-300 hover:scale-[1.02] hover:shadow-lg sm:gap-6"><div className="relative aspect-[7/5] w-32 shrink-0 overflow-hidden rounded-lg bg-[#edf2fc] sm:w-40 md:w-48 lg:w-56">{post.coverUrl&&<Image src={post.coverUrl} alt={post.title} fill sizes="224px" className="object-cover" />}</div><div className="flex min-w-0 flex-1 flex-col gap-4 sm:gap-6"><h3 className="font-sans text-base font-semibold leading-6 text-[#1c3873] sm:text-lg">{post.title}</h3><p className="line-clamp-4 font-sans text-sm leading-[150%] text-[#5e5f5c]">{post.excerpt}</p></div></Link>
}
export async function BlogSection() {
 const t=await getTranslations('learningJourney'), tb=await getTranslations('blog'), locale=await getLocale()
 let posts:BlogPost[]=[]
 try{posts=(await createServerApiClient(undefined,locale).get<BlogPage>('/public/blogs',{params:{page:0,size:3}})).data.content}catch{return null}
 if(!posts.length)return null
 const featured=posts[0]!
 return <section aria-labelledby="learning-journey-heading" className="content-auto-section w-full bg-white px-5 py-12 max-md:py-8 xl:px-32"><div className="container mx-auto"><div className="flex flex-wrap items-center justify-between gap-4"><h2 id="learning-journey-heading" className="m-0 font-heading text-[40px] font-semibold leading-[48px] tracking-[-1px] text-[#3b82f6] max-md:text-[32px] max-md:leading-[38px] max-sm:text-[24px] max-sm:leading-[29px]">{t('title')}</h2><Link href="/blogs" className="inline-flex h-11 items-center gap-2 rounded-md border border-blue-200 px-5 text-base font-semibold text-[#2563eb] hover:bg-blue-50">{tb('viewAll')}<ChevronRight size={20} /></Link></div><div className="mt-8 flex flex-col gap-8 lg:flex-row lg:gap-6"><Link href={`/blogs/${featured.slug}`} className="flex w-full flex-1 flex-col items-start gap-4 rounded-lg p-2 no-underline transition-all duration-300 hover:scale-[1.02] hover:shadow-lg lg:min-w-0"><div className="relative aspect-[3/2] w-full overflow-hidden rounded-lg bg-[#edf2fc]">{featured.coverUrl&&<Image src={featured.coverUrl} alt={featured.title} fill sizes="(max-width:768px) 100vw, 50vw" className="object-cover" />}</div><h3 className="font-sans text-lg font-semibold leading-6 text-[#1c3873]">{featured.title}</h3><p className="line-clamp-4 font-sans text-sm leading-[150%] text-[#5e5f5c]">{featured.excerpt}</p></Link><div className="flex w-full flex-1 flex-col gap-6 sm:gap-8 lg:min-w-0">{posts.slice(1).map(post=><SideCard key={post.id} post={post} />)}</div></div></div></section>
}
