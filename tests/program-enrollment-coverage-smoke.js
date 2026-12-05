// Read-only checks against the real local preview. Uses isolated browser contexts.
async page => {
 const api='http://localhost:18080'
 const links=await (await page.request.get(api+'/public/preview/links')).json()
 const programId=new URL(links.semester).searchParams.get('programId')
 const browser=page.context().browser()
 const errors=[]
 async function session(email, redirect){
  const context=await browser.newContext({viewport:{width:1200,height:1000}})
  await context.addCookies([{name:'locale',value:'en',domain:'localhost',path:'/'}])
  const tab=await context.newPage();tab.on('pageerror',error=>errors.push(error.message))
  if(email){
   await tab.goto('http://localhost:3024/login?redirect='+encodeURIComponent(redirect))
   await tab.getByLabel('Email or mobile number',{exact:true}).fill(email)
   await tab.getByRole('button',{name:'Continue',exact:true}).click()
   await tab.getByLabel('Password',{exact:true}).fill('Learning123')
   await tab.getByRole('button',{name:'Sign in',exact:true}).click()
   await tab.waitForURL('http://localhost:3024'+redirect)
  }else await tab.goto('http://localhost:3024'+redirect)
  return {context,tab}
 }
 {
  const {context,tab}=await session('credits@preview.test','/student/collections')
  try{
   await tab.locator(`a[href="/student/collections/${programId}"]`).click()
   await tab.getByRole('progressbar',{name:'Program progress',exact:true}).waitFor()
   await tab.getByRole('img',{name:'Completed: Foundations of Faith',exact:true}).waitFor()
   if(await tab.getByText('Program courses and requirements',{exact:true}).count())throw new Error('Old program details remain')
   await tab.screenshot({path:'/private/tmp/my-programs-progress-curriculum.png',fullPage:true})
  }finally{await context.close()}
 }
 {
  const {context,tab}=await session('program@preview.test',`/student/collections/${programId}`)
  try{
   await context.route('**/student/collections/*/curriculum',async route=>{
    const response=await route.fetch();const curriculum=await response.json()
    await route.fulfill({response,json:{...curriculum,availableCourses:curriculum.availableCourses.map((course,index)=>index===0?{...course,completed:true,earnedCredits:null}:course)}})
   })
   await tab.reload()
   await tab.getByRole('progressbar',{name:'Program progress',exact:true}).waitFor()
   await tab.getByRole('img',{name:'Completed: Foundations of Faith',exact:true}).waitFor()
   await tab.getByRole('link',{name:'Program details',exact:true}).waitFor()
   if(await tab.getByRole('button',{name:/cart|^Enroll:|^Select:|Register|Confirm enrollment/i}).count())throw new Error('Program progress has purchasing or registration controls')
   await tab.getByText('Not started',{exact:true}).first().waitFor()
   for(const width of [1200,390]){
    await tab.setViewportSize({width,height:1000})
    await tab.evaluate(()=>new Promise(resolve=>requestAnimationFrame(()=>requestAnimationFrame(resolve))))
    if(await tab.evaluate(()=>document.documentElement.scrollWidth>innerWidth))throw new Error('Program progress overflows at '+width)
    await tab.screenshot({path:`/private/tmp/program-progress-${width}.png`,fullPage:true})
   }
  }finally{await context.close()}
 }
 {
  const {context,tab}=await session('program@preview.test','/student/enrollment?tab=program')
  try{
   // Legacy completion without a separate credit record must still show the check.
   let markCompleted=true
   const registrations=[]
   let reject=true
   let confirmed=[]
   await context.route('**/student/collections/*/registrations/confirm',async route=>{
    if(route.request().method()!=='POST')return route.continue()
    registrations.push(route.request().postDataJSON())
    if(reject)return route.fulfill({status:409,json:{message:'A selected class is no longer available'}})
    confirmed=route.request().postDataJSON().courseIds
    await route.fulfill({status:200,json:[]})
   })
   await context.route('**/student/collections/*/curriculum',async route=>{
    const response=await route.fetch();const curriculum=await response.json()
    await route.fulfill({response,json:{...curriculum,availableCourses:curriculum.availableCourses.map((course,index)=>({...course,...(index===0?{completed:markCompleted,earnedCredits:null}:{}),...(course.offerings?.some(offering=>confirmed.includes(offering.courseId))?{enrolled:true,courseId:course.offerings.find(offering=>confirmed.includes(offering.courseId)).courseId}:{})}))}})
   })
   await tab.reload()
   await tab.getByRole('img',{name:'Completed: Foundations of Faith',exact:true}).waitFor()
   if(await tab.getByRole('button',{name:'Enroll: Foundations of Faith',exact:true}).count())throw new Error('A completed course still has an enroll control')

   await tab.getByRole('tab',{name:'Program enroll',exact:true}).waitFor()
   await tab.getByRole('tab',{name:'Semester enroll',exact:true}).waitFor()
   markCompleted=false
   await tab.reload()
   await tab.getByRole('button',{name:'Enroll: Foundations of Faith',exact:true}).click()
   await tab.getByRole('list',{name:'Offerings for Foundations of Faith',exact:true}).waitFor()
   if(registrations.length)throw new Error('Multiple offerings registered without a choice')
   const choices=tab.getByRole('list',{name:'Offerings for Foundations of Faith',exact:true})
   await choices.getByRole('button',{name:/^Select:/}).first().click()
   await choices.getByRole('button',{name:/^Select:/}).nth(1).click()
   await tab.getByRole('button',{name:'Enroll: Quran Studies',exact:true}).click()
   if(registrations.length)throw new Error('Selecting courses registered before confirmation')
   const selection=tab.getByRole('region',{name:'Your selection',exact:true})
   await selection.getByText('2 courses · 6 credits',{exact:true}).waitFor()
   await tab.getByRole('button',{name:'Enroll: Quran Studies',exact:true}).click()
   await selection.getByText('1 course · 3 credits',{exact:true}).waitFor()
   await tab.getByRole('button',{name:'Enroll: Quran Studies',exact:true}).click()
   if(await tab.getByRole('button',{name:'Expand: Quran Studies',exact:true}).getAttribute('aria-expanded')!=='false')throw new Error('Single-offering plus expanded the row')
   for(const width of [1200,390]){
    await tab.setViewportSize({width,height:1000})
    await tab.evaluate(()=>new Promise(resolve=>requestAnimationFrame(()=>requestAnimationFrame(resolve))))
    if(await tab.evaluate(()=>document.documentElement.scrollWidth>innerWidth))throw new Error('Program enrollment overflows at '+width)
    if(width===390){
     const options=tab.getByRole('list',{name:'Offerings for Foundations of Faith',exact:true}).getByRole('listitem')
     const first=await options.nth(0).boundingBox(),second=await options.nth(1).boundingBox()
     if(!first||!second||Math.abs(first.y-second.y)>1||second.x<=first.x)throw new Error('Offering cards do not fit two across on mobile')
    }
    await tab.screenshot({path:`/private/tmp/program-enroll-curriculum-${width}.png`,fullPage:true})
   }

   await tab.getByRole('button',{name:'Confirm enrollment',exact:true}).click()
   await tab.getByRole('alert').filter({hasText:'A selected class is no longer available'}).waitFor()
   await selection.getByText('2 courses · 6 credits',{exact:true}).waitFor()
   reject=false
   await tab.getByRole('button',{name:'Confirm enrollment',exact:true}).click()
   await tab.getByText('Enrollment confirmed',{exact:true}).waitFor()
   await tab.getByRole('link',{name:'Continue: Quran Studies',exact:true}).waitFor()
   if(registrations.length!==2||registrations[1].courseIds.length!==2||!registrations[1].courseIds.includes(new URL(links.course2).searchParams.get('courseId')))throw new Error('Confirmation did not submit both selected offerings')
   if(await tab.getByRole('button',{name:'Confirm enrollment',exact:true}).isEnabled())throw new Error('Confirmed selection was not cleared')
   await tab.getByRole('tab',{name:'Self enroll',exact:true}).click()
   await tab.getByText('Part of your Islamic Studies · Preview diploma enrollment.',{exact:true}).first().waitFor()
  }finally{await context.close()}
 }
 {
  const {context,tab}=await session('mixed@preview.test','/student/enrollment?tab=courses')
  try{
   for(const title of ['Foundations of Faith','Quran Studies','Arabic Reading','Prophetic Biography']){
    const response=tab.waitForResponse(r=>r.url().endsWith('/student/enrollment/preview')&&r.request().method()==='POST')
    await tab.getByRole('checkbox',{name:new RegExp(title)}).check()
    if(!(await response).ok())throw new Error('Selection failed')
   }
   await tab.getByText('Part of your Foundations diploma enrollment.',{exact:true}).first().waitFor()
   await tab.getByText('Covered by your Preview semester enrollment.',{exact:true}).first().waitFor()
   await tab.getByText('Pay 600 BDT',{exact:true}).first().waitFor()
   await tab.getByRole('listitem').filter({has:tab.getByRole('checkbox',{name:/Hadith Studies/})}).getByText('Pay 600 BDT',{exact:true}).waitFor()
   if(await tab.getByText(/500 BDT|extra credit/i).count())throw new Error('Per-credit pricing remains')
   if(await tab.getByRole('checkbox',{name:/Use .* access/}).count())throw new Error('Coverage still requires a manual choice')
   await tab.screenshot({path:'/private/tmp/self-enroll-automatic-coverage.png',fullPage:true})
   await tab.getByRole('button',{name:'Review checkout',exact:true}).click()
   await tab.waitForURL('**/checkout')
   await tab.getByRole('button',{name:'Pay 600 BDT with SSLCommerz',exact:true}).waitFor()
   await tab.getByText('Part of your Foundations diploma enrollment.',{exact:true}).first().waitFor()
   await tab.getByText('Covered by your Preview semester enrollment.',{exact:true}).waitFor()
   for(const width of [1200,390]){
    await tab.setViewportSize({width,height:1000})
    await tab.evaluate(()=>new Promise(resolve=>requestAnimationFrame(()=>requestAnimationFrame(resolve))))
    await tab.screenshot({path:`/private/tmp/checkout-auto-coverage-${width}.png`,fullPage:true})
    if(await tab.evaluate(()=>document.documentElement.scrollWidth>innerWidth))throw new Error('Checkout overflow at '+width)
   }
  }finally{await context.close()}
 }
 {
  const {context,tab}=await session(null,'/courses/preview-course-6')
  try{
   await tab.getByRole('button',{name:'Enroll Now',exact:true}).click()
   await tab.waitForURL('**/checkout')
   await tab.getByRole('heading',{name:'Your purchase',exact:true}).waitFor()
   await tab.goto('http://localhost:3024/courses/preview-course-5')
   await tab.getByRole('button',{name:'Enroll Now',exact:true}).click()
   await tab.waitForURL('**/checkout')
   const summary=tab.getByRole('complementary',{name:'Your purchase',exact:true})
   await summary.getByText('Hadith Studies',{exact:true}).waitFor()
   await summary.getByText('Islamic History',{exact:true}).waitFor()
   if(await summary.getByRole('listitem').count()!==2)throw new Error('Course Enroll did not preserve the course cart')
  }finally{await context.close()}
 }
 {
  const context=await browser.newContext({viewport:{width:1200,height:1000}})
  await context.addCookies([{name:'locale',value:'en',domain:'localhost',path:'/'}])
  await context.route('**/public/semesters',async route=>{
   const response=await route.fetch();const list=await response.json()
   await route.fulfill({response,json:list.map(item=>({...item,registrationOpen:false,enrollmentPriceBdt:null}))})
  })
  const tab=await context.newPage()
  try{
   await tab.goto('http://localhost:3024/programs/preview-foundations')
   await tab.getByText('Closed',{exact:true}).waitFor()
   await tab.getByRole('heading',{name:'7,500 BDT',exact:true}).waitFor()
   if(await tab.getByRole('button',{name:'Full program',exact:true}).count())throw new Error('Unpriced full-program toggle is visible')
   await tab.screenshot({path:'/private/tmp/semester-only-closed-price.png',fullPage:true})
  }finally{await context.close()}
 }
 if(errors.length)throw new Error(errors.join('\n'))
 return {passed:true,verified:['program progress without full purchase','green completed checks','separate semester/program tabs','program selection and final confirmation with retry','progress without purchase controls','automatic program/semester coverage','listed price for uncovered courses','no per-credit fee','mobile/desktop checkout','course Enroll merges the course cart']}
}
