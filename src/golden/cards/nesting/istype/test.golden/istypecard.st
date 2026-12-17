Simply try creating the card and checking if it has the nested cards

	test create the card
		data Root root
		data Index idx
		data Pane pane
		contract root Lifecycle nest idx
		contract root Lifecycle nest pane
		
		match root text
			hello, world