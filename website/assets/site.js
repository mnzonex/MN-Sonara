(function(){
  "use strict";
  var menuButton=document.getElementById("menu-toggle");
  var menu=document.getElementById("nav-links");
  if(menuButton&&menu){
    menuButton.addEventListener("click",function(){
      var open=menuButton.getAttribute("aria-expanded")==="true";
      menuButton.setAttribute("aria-expanded",String(!open));
      menuButton.setAttribute("aria-label",open?"Open navigation menu":"Close navigation menu");
      menu.classList.toggle("is-open",!open);
    });
    menu.querySelectorAll("a").forEach(function(link){
      link.addEventListener("click",function(){
        menu.classList.remove("is-open");
        menuButton.setAttribute("aria-expanded","false");
        menuButton.setAttribute("aria-label","Open navigation menu");
      });
    });
    document.addEventListener("click",function(event){
      if(!menu.contains(event.target)&&!menuButton.contains(event.target)){
        menu.classList.remove("is-open");
        menuButton.setAttribute("aria-expanded","false");
        menuButton.setAttribute("aria-label","Open navigation menu");
      }
    });
  }

  var revealNodes=document.querySelectorAll(".reveal-item,.content-panel,.about-card,.donate-box");
  if("IntersectionObserver" in window&&!window.matchMedia("(prefers-reduced-motion: reduce)").matches){
    revealNodes.forEach(function(node){node.classList.add("reveal-item");});
    var observer=new IntersectionObserver(function(entries){
      entries.forEach(function(entry){
        if(entry.isIntersecting){
          entry.target.classList.add("is-visible");
          observer.unobserve(entry.target);
        }
      });
    },{threshold:.12});
    revealNodes.forEach(function(node){observer.observe(node);});
  }else{
    revealNodes.forEach(function(node){node.classList.add("is-visible");});
  }

  var copyButton=document.getElementById("copy-payid");
  var copyStatus=document.getElementById("copy-status");
  if(copyButton){
    copyButton.addEventListener("click",function(){
      var value=copyButton.getAttribute("data-copy")||"";
      var copyPromise=navigator.clipboard&&navigator.clipboard.writeText
        ?navigator.clipboard.writeText(value)
        :Promise.reject(new Error("Clipboard unavailable"));
      copyPromise.then(function(){
        copyButton.textContent="Copied";
        if(copyStatus)copyStatus.textContent="Binance Pay ID copied.";
      }).catch(function(){
        var field=document.getElementById("payid-value");
        if(field){
          var range=document.createRange();
          range.selectNodeContents(field);
          var selection=window.getSelection();
          if(selection){selection.removeAllRanges();selection.addRange(range);}
        }
        if(copyStatus)copyStatus.textContent="Select and copy the Pay ID above.";
      });
    });
  }
})();