async page => {
 const context=await page.context().browser().newContext({viewport:{width:1200,height:900}})
 const tab=await context.newPage(),origin='http://localhost:3024',id='11111111-1111-4111-8111-111111111111',classId='22222222-2222-4222-8222-222222222222'
 const errors=[],requests=[];let role='ADMIN',reject=true
 tab.on('pageerror',error=>errors.push(error.message))
 async function cookies(){await context.addCookies([{name:'session',value:'1',url:origin},{name:'locale',value:'en',url:origin},{name:'user_roles',value:encodeURIComponent(JSON.stringify([role])),url:origin}])}
 const live={liveClassId:classId,liveClassItemId:'slot',title:'Scheduled workshop',scheduled:true,status:'SCHEDULED',startsAt:'2030-01-01T10:00:00Z',endsAt:'2030-01-01T11:00:00Z',startUrl:'https://old.example/meeting'}
 const course={courseId:id,courseTemplateId:id,title:'Test course',studyMode:'SELF_PACED',categories:[],instructors:[],sections:[{sectionId:'section',title:'First section',position:1,items:[{itemId:'slot',itemType:'LIVE_CLASS',position:1,liveClass:live}]}]}
 await context.route('**/*',async route=>{
  const req=route.request(),path=new URL(req.url()).pathname
  const reply=(json,status=200)=>route.fulfill({status,json,headers:{'access-control-allow-origin':origin,'access-control-allow-credentials':'true','access-control-allow-headers':'*','access-control-allow-methods':'GET,POST,PUT,OPTIONS'}})
  if(req.method()==='OPTIONS')return reply({})
  if(path==='/api/auth/refresh')return reply({accessToken:'switch-test'})
  if(path==='/me')return reply({id,fullName:'Preview Teacher',roles:[role]})
  if(req.resourceType()==='document'||req.headers().rsc||req.headers()['next-router-prefetch'])return route.continue()
  if(path===`/live-classes/${classId}/meeting-link`){requests.push(req.postDataJSON());return reject?reply({message:'Unable to save link'},409):reply({...live,joinUrl:req.postDataJSON().meetingUrl})}
  if(path==='/admin/live-classes')return reply({content:[live],totalPages:1})
  if(path==='/admin/courses/'+id||path==='/instructor/courses/'+id)return reply(course)
  if(path==='/instructor/dashboard')return reply({upcomingLiveClasses:[live],assignedCourses:[]})
  if(path==='/instructor/google-meet/connection')return reply({connected:true,email:'teacher@example.com'})
  if(path.startsWith('/admin/')||path.startsWith('/public/'))return reply([])
  return route.continue()
 })
 try{
  await cookies();await tab.goto(origin+'/admin/live-classes')
  await tab.getByRole('button',{name:'Switch meeting: Scheduled workshop',exact:true}).first().click()
  const dialog=tab.getByRole('dialog',{name:'Manual meeting link',exact:true})
  await dialog.getByRole('textbox',{name:'Meeting URL',exact:true}).fill('http://meet.example/invalid')
  await dialog.getByRole('button',{name:'Save',exact:true}).click()
  await dialog.getByRole('alert').filter({hasText:'HTTPS'}).waitFor()
  if(requests.length)throw Error('Invalid URL submitted')
  await dialog.getByRole('textbox',{name:'Meeting URL',exact:true}).fill('https://meet.example/replacement')
  await dialog.getByRole('button',{name:'Save',exact:true}).click()
  await dialog.getByRole('alert').filter({hasText:'Unable to save link'}).waitFor()
  if(await dialog.getByRole('textbox').inputValue()!=='https://meet.example/replacement')throw Error('URL lost after failure')
  reject=false
  await dialog.getByRole('button',{name:'Save',exact:true}).click()
  await dialog.waitFor({state:'hidden'})
  await tab.goto(origin+'/admin/courses/'+id)
  await tab.getByRole('tab',{name:'Curriculum',exact:true}).click()
  await tab.getByRole('button',{name:'Switch meeting: Scheduled workshop',exact:true}).click()
  await dialog.getByRole('textbox').fill('https://meet.example/admin')
  await dialog.getByRole('button',{name:'Save',exact:true}).click()
  await dialog.waitFor({state:'hidden'})
  role='INSTRUCTOR';await cookies();await tab.evaluate(()=>localStorage.clear())
  await tab.goto(origin+'/instructor/courses/'+id)
  await tab.getByRole('tab',{name:'Curriculum',exact:true}).click()
  await tab.getByRole('button',{name:'Switch meeting: Scheduled workshop',exact:true}).click()
  await dialog.getByRole('textbox').fill('https://meet.example/teacher')
  await tab.setViewportSize({width:390,height:900})
  await tab.evaluate(()=>new Promise(resolve=>requestAnimationFrame(()=>requestAnimationFrame(resolve))))
  if(await tab.evaluate(()=>document.documentElement.scrollWidth>innerWidth))throw Error('Switch dialog overflows on phone')
  await tab.screenshot({path:'/private/tmp/manual-meeting-switch-390.png',fullPage:true})
  await dialog.getByRole('button',{name:'Save',exact:true}).click()
  await dialog.waitFor({state:'hidden'})
  await tab.goto(origin+'/instructor/live-classes')
  await tab.getByRole('button',{name:'Switch meeting: Scheduled workshop',exact:true}).click()
  await dialog.getByRole('textbox').waitFor()
  if(requests.length!==4)throw Error('Unexpected submissions '+requests.length)
  if(errors.length)throw Error(errors.join('\n'))
  return {passed:true,verified:['admin and teacher course actions','admin and teacher class lists','HTTPS validation','error retry','single URL save','mobile compact dialog']}
 }finally{await context.close()}
}
