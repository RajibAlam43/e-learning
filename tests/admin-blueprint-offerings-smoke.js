// Isolated browser API fixtures; run against the local frontend on :3024.
async page => {
  const origin='http://127.0.0.1:3024', id='11111111-1111-4111-8111-111111111111', second='22222222-2222-4222-8222-222222222222', semester='33333333-3333-4333-8333-333333333333';
  const course={courseId:id,courseTemplateId:second,title:'Arabic I',slug:'arabic-morning',status:'DRAFT',priceBdt:1500,credits:3,lessonCount:20,videoCount:8,quizCount:2,liveSessionCount:4,sections:[],instructors:[],categories:[]};
  let blueprint={courseTemplateId:second,title:'Arabic I',credits:3,lessonCount:12,videoCount:8,quizCount:2,liveSessionCount:4,sections:[]};
  const created=[],errors=[];
  page.on('pageerror',e=>errors.push(e.message)); page.on('dialog',d=>d.accept());
  await page.route('**/*',async route=>{
    const request=route.request(),url=new URL(request.url()),path=url.pathname,method=request.method();
    const reply=body=>route.fulfill({contentType:'application/json',headers:{'access-control-allow-origin':origin,'access-control-allow-credentials':'true','access-control-allow-headers':'*','access-control-allow-methods':'GET,POST,PUT,OPTIONS'},body:JSON.stringify(body)});
    if(method==='OPTIONS')return reply({});
    if(path==='/api/auth/refresh')return reply({accessToken:'admin-fixture-token'});
    if(path==='/me')return reply({id,fullName:'Admin',roles:['ADMIN']});
    if(request.resourceType()==='document'||request.headers().rsc||request.headers()['next-router-prefetch'])return route.continue();
    if(path==='/admin/courses/'+id)return reply(course);
    if(path==='/admin/courses/'+id+'/blueprint'){if(method==='PUT')blueprint={...blueprint,lessonCount:course.lessonCount};return reply(blueprint);}
    if(path==='/admin/courses/'+id+'/offerings'){
      if(method==='POST'){const body=JSON.parse(request.postData());created.push(body);return reply({...course,courseId:second,slug:body.slug});}
      return reply([course]);
    }
    if(path==='/admin/semesters')return reply([{semesterId:semester,name:'Spring 2030',code:'SPRING-2030'}]);
    if(path.endsWith('/prerequisites'))return reply({requiredCourses:[]});
    if(path.startsWith('/admin/'))return reply([]);
    if(url.origin===origin)return route.continue();return reply([]);
  });
  await page.context().addCookies([{name:'session',value:'1',url:origin},{name:'locale',value:'en',url:origin},{name:'user_roles',value:encodeURIComponent('["ADMIN"]'),url:origin}]);
  await page.setViewportSize({width:390,height:900});
  await page.goto(origin+'/admin/courses/'+id);
  await page.getByRole('tab',{name:'Blueprint',exact:true}).click();
  await page.getByRole('heading',{name:'Course blueprint',exact:true}).waitFor();
  await page.getByRole('button',{name:'Save this offering as blueprint',exact:true}).click();
  await page.getByText('Blueprint updated. Existing offerings were unchanged.',{exact:true}).waitFor();
  if(blueprint.lessonCount!==20)throw Error('Blueprint was not saved');
  await page.screenshot({path:'/tmp/gii-admin-blueprint-390.png',fullPage:true,animations:'disabled'});
  await page.getByRole('tab',{name:'Offerings',exact:true}).click();
  for(const source of ['empty','offering','blueprint']){
    await page.getByLabel('Curriculum starting point',{exact:true}).selectOption(source);
    if(source==='offering')await page.getByLabel('Source offering',{exact:true}).selectOption(id);
    await page.getByLabel('Semester',{exact:false}).selectOption(semester);
    await page.getByPlaceholder('arabic-1-spring-2027-a').fill('arabic-'+source);
    const response = page.waitForResponse(r => r.url().endsWith('/admin/courses/'+id+'/offerings') && r.request().method()==='POST');
    await page.getByRole('button',{name:'Create cohort',exact:true}).click();
    await response;
    await page.getByRole('button',{name:'Create cohort',exact:true}).waitFor();
  }
  if(created.length!==3||created[0].copyContent!==false||created[1].sourceOfferingId!==id||created[2].copyContent!==true||created[2].sourceOfferingId)throw Error('Wrong copy-mode payload: '+JSON.stringify(created));
  if(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth))throw Error('Offering editor overflows on mobile');
  if(errors.length)throw Error(errors.join('\n'));
  return{copyModes:created.map(x=>({copyContent:x.copyContent,sourceOfferingId:x.sourceOfferingId})),blueprintSaved:true,errors};
}
