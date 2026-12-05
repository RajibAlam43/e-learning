// Isolated browser checks; only the academic record response is mocked.
async page => {
 const context=await page.context().browser().newContext({viewport:{width:1200,height:900}})
 await context.addCookies([{name:'locale',value:'en',domain:'localhost',path:'/'}])
 const tab=await context.newPage(),errors=[]
 tab.on('pageerror',error=>errors.push(error.message))
 try {
  await tab.goto('http://localhost:3024/login?redirect=%2Fstudent%2Fcertificates%3Ftab%3Dacademic')
  await tab.getByLabel('Email or mobile number',{exact:true}).fill('credits@preview.test')
  await tab.getByRole('button',{name:'Continue',exact:true}).click()
  await tab.getByLabel('Password',{exact:true}).fill('Learning123')
  await tab.getByRole('button',{name:'Sign in',exact:true}).click()
  await tab.getByRole('heading',{name:'Academic record',exact:true}).waitFor()
  await tab.getByText('3 credits earned',{exact:true}).waitFor()
  let state='populated'
  await context.route('**/student/academic-progress',async route=>{
   if(state==='error')return route.fulfill({status:500,json:{message:'Test error'}})
   const response=await route.fetch(),data=await response.json()
   await route.fulfill({response,json:{...data,semesters:[{id:'semester',code:'F26',name:'Fall 2026'}],academicRecord:{...data.academicRecord,totalCredits:state==='empty'?0:9,achievements:state==='empty'?[]:[
    {achievementId:'cohort',courseTitle:'Quran Studies',credits:3,source:'COMPLETION',studyMode:'COHORT_BASED',semesterId:'semester',achievedAt:'2026-10-01T10:00:00Z'},
    {achievementId:'self-paced',courseTitle:'Arabic Reading',credits:3,source:'COMPLETION',studyMode:'SELF_PACED',semesterId:'semester',achievedAt:'2026-11-12T10:00:00Z'},
    {achievementId:'waiver',courseTitle:'Islamic History',credits:3,source:'EXEMPTION',achievedAt:'2026-11-13T10:00:00Z'}
   ]}}})
  })
  await tab.reload()
  await tab.getByText('9 credits earned',{exact:true}).waitFor()
  const history=tab.getByRole('table',{name:'Completed courses',exact:true})
  await history.getByRole('row').filter({hasText:'Quran Studies'}).getByText('Fall 2026',{exact:true}).last().waitFor()
  await history.getByRole('row').filter({hasText:'Arabic Reading'}).getByText('Nov 12, 2026',{exact:true}).last().waitFor()
  await history.getByRole('row').filter({hasText:'Islamic History'}).getByText('Credit waiver',{exact:true}).last().waitFor()
  if(await tab.getByText(/Each course curriculum|No semester assigned|Awarded credits/).count())throw new Error('Verbose academic copy remains')
  for(const width of [1200,390]){
   await tab.setViewportSize({width,height:900})
   await tab.evaluate(()=>new Promise(resolve=>requestAnimationFrame(()=>requestAnimationFrame(resolve))))
   if(await tab.evaluate(()=>document.documentElement.scrollWidth>innerWidth))throw new Error('Academic record overflow at '+width)
   await tab.screenshot({path:`/private/tmp/academic-record-${width}.png`,fullPage:true})
  }
  state='empty';await tab.reload()
  await tab.getByText('No completed courses yet.',{exact:true}).waitFor()
  state='error';await tab.reload()
  await tab.getByRole('alert').filter({hasText:'Unable to load academic record.'}).waitFor()
  state='populated';await tab.getByRole('button',{name:'Retry',exact:true}).click()
  await tab.getByText('9 credits earned',{exact:true}).waitFor()
  if(errors.length)throw new Error(errors.join('\n'))
  return {passed:true,verified:['earned credit total','cohort semester','self-paced completion date','waivers labeled','compact desktop/mobile history','empty and retry states']}
 }finally{await context.close()}
}
